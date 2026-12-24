package com.gachibook.pricerange;

import static com.gachibook.common.security.PrincipalType.OPERATOR;
import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.ConcurrentRequests;
import com.gachibook.support.ConcurrentRequests.Sql;
import java.net.http.HttpResponse;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

class AdminPriceRangeApiTest extends PriceRangeTestBase {

    private static final String[] SEED = {"0~1", "1~30000", "30000~50000", "50000~100000", "100000~"};

    @Autowired
    DataSource dataSource;

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            GET    | /api/admin/price-ranges             | {}
            POST   | /api/admin/price-ranges             | {"lowerBound":1,"upperBound":2}
            PUT    | /api/admin/price-ranges/1           | {"lowerBound":0,"upperBound":1,"version":0}
            PUT    | /api/admin/price-ranges/order       | {"items":[{"id":1,"version":0}]}
            DELETE | /api/admin/price-ranges/1?version=0 | {}
            """)
    void 운영_담당과_방문자는_쓸_수_없다(String method, String path, String body) throws Exception {
        expectError(sendJson(method, path, bearer(OPERATOR, OPERATIONS), body), 403, "FORBIDDEN");
        expectError(sendJson(method, path, request -> request, body), 401, "UNAUTHENTICATED");
        assertThat(ranges()).containsExactly(SEED);
    }

    @ParameterizedTest
    @ValueSource(longs = {CONTENT, SUPER_ADMIN})
    void 콘텐츠_담당과_최고_관리자는_쓸_수_있다(long operator) throws Exception {
        JsonNode data = expectOk(get(ADMIN, bearer(OPERATOR, operator)));

        assertThat(ranges(data)).containsExactly(SEED);
        assertThat(gaps(data)).isEmpty();
    }

    @Test
    void 지우면_빈틈을_알리고_그_자리에_맞닿게_추가할_수_있다() throws Exception {
        assertThat(gaps(expectOk(delete(4, 0)))).containsExactly("50000~100000");
        assertThat(gaps(expectOk(delete(5, 0)))).containsExactly("50000~");

        JsonNode added = expectCreated(create(50000, 70000));
        assertThat(ranges(added)).containsExactly("0~1", "1~30000", "30000~50000", "50000~70000");
        assertThat(gaps(added)).containsExactly("70000~");
        assertThat(gaps(expectCreated(create(70000, null)))).isEmpty();
    }

    @Test
    void 겹치는_구간은_추가하거나_수정할_수_없다() throws Exception {
        expectError(create(29999, 30001), 422, "PRICE_RANGE_OVERLAPPED");
        expectError(create(200000, null), 422, "PRICE_RANGE_OVERLAPPED");
        expectError(create(0, null), 422, "PRICE_RANGE_OVERLAPPED");
        expectError(update(3, 30000, 50001, 0), 422, "PRICE_RANGE_OVERLAPPED");
        expectError(update(3, 30000, null, 0), 422, "PRICE_RANGE_OVERLAPPED");
        assertThat(ranges()).containsExactly(SEED);
    }

    @Test
    void 자기_범위_안에서_좁히면_저장되고_새_버전을_돌려준다() throws Exception {
        JsonNode data = expectOk(update(3, 35000, 45000, 0));

        assertThat(gaps(data)).containsExactly("30000~35000", "45000~50000");
        assertThat(data.get("items").get(2).get("version").asLong()).isEqualTo(1);
    }

    @Test
    void 하한은_0_이상이고_상한은_하한보다_커야_한다() throws Exception {
        expectFieldError(create(-1, 1), "lowerBound");
        expectFieldError(create(null, 1), "lowerBound");
        expectFieldError(create(5, 5), "upperBound");
        expectFieldError(create(5, 4), "upperBound");
        expectFieldError(update(3, 5, 5, 0), "upperBound");
        assertThat(ranges()).containsExactly(SEED);
    }

    @Test
    void 먼저_바뀐_구간은_수정하거나_삭제할_수_없다() throws Exception {
        expectOk(update(3, 30000, 40000, 0));

        expectError(update(3, 30000, 45000, 0), 409, "CONFLICT_MODIFIED");
        expectError(delete(3, 0), 409, "CONFLICT_MODIFIED");
        expectError(update(999, 1, 2, 0), 404, "NOT_FOUND");
        expectError(delete(999, 0), 404, "NOT_FOUND");
    }

    @Test
    void 순서를_바꾼다() throws Exception {
        assertThat(ranges(expectOk(reorder(5, 4, 3, 2, 1))))
                .containsExactly("100000~", "50000~100000", "30000~50000", "1~30000", "0~1");
    }

    @Test
    void 옛_목록으로는_순서를_바꿀_수_없다() throws Exception {
        expectError(reorder(5, 4, 3, 2), 409, "CONFLICT_MODIFIED");
        expectError(reorder(5, 4, 3, 2, 2), 409, "CONFLICT_MODIFIED");
        expectOk(update(3, 30000, 40000, 0));
        expectError(reorder(5, 4, 3, 2, 1), 409, "CONFLICT_MODIFIED");
        expectOk(delete(4, 0));
        expectError(reorder(5, 4, 3, 2, 1), 409, "CONFLICT_MODIFIED");
        expectCreated(create(50000, 60000));
        expectError(reorder(5, 3, 2, 1), 409, "CONFLICT_MODIFIED");
        assertThat(ranges()).containsExactly("0~1", "1~30000", "30000~40000", "100000~", "50000~60000");
    }

    // 서비스의 확인을 통과한 뒤 DB 제약에 걸리는 경우
    @Test
    void 저장하는_순간_겹치는_구간이_먼저_저장되면_거절한다() throws Exception {
        expectOk(delete(5, 0));

        expectError(ConcurrentRequests.duringUncommitted(dataSource, insert(100000, 200000), () -> create(150000, null)),
                422, "PRICE_RANGE_OVERLAPPED");
        assertThat(ranges()).containsExactly("0~1", "1~30000", "30000~50000", "50000~100000", "100000~200000");
    }

    // 배타 제약은 행을 넣은 뒤에 확인하므로 두 저장이 서로를 기다리는 교착이 생길 수 있다
    @Test
    void 서로_기다리다_취소되어도_겹침으로_답한다() throws Exception {
        expectOk(delete(5, 0));
        Sql first = connection -> {
            // 교착을 알아채고 취소되는 쪽을 요청으로 고정
            try (var s = connection.createStatement()) {
                s.execute("set local deadlock_timeout = '30s'");
            }
            insert(100000, 200000).run(connection);
        };

        expectError(ConcurrentRequests.duringUncommitted(dataSource, first, insert(250000, 400000),
                () -> create(150000, 300000)), 422, "PRICE_RANGE_OVERLAPPED");
    }

    @RepeatedTest(5)
    void 같은_순간에_겹치게_추가하면_하나만_저장된다() throws Exception {
        expectOk(delete(5, 0));

        List<HttpResponse<String>> responses =
                ConcurrentRequests.together(List.of(() -> create(100000, 200000), () -> create(150000, null)));

        assertThat(responses).extracting(HttpResponse::statusCode).containsExactlyInAnyOrder(201, 422);
        assertThat(ranges()).hasSize(5);
    }

    private void expectFieldError(HttpResponse<String> response, String field) {
        JsonNode errors = expectError(response, 400, "VALIDATION_FAILED").get("fieldErrors");
        assertThat(errors).hasSize(1);
        assertThat(errors.get(0).get("field").asString()).isEqualTo(field);
    }

    private static Sql insert(int lower, int upper) {
        return connection -> {
            try (var s = connection.prepareStatement("""
                    insert into price_range (lower_bound, upper_bound, display_order, version, created_at, updated_at)
                    values (?, ?, 9, 0, now(), now())
                    """)) {
                s.setInt(1, lower);
                s.setInt(2, upper);
                s.execute();
            }
        };
    }
}
