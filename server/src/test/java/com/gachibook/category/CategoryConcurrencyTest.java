package com.gachibook.category;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.ConcurrentRequests;
import com.gachibook.support.ConcurrentRequests.Sql;
import java.net.http.HttpResponse;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class CategoryConcurrencyTest extends CategoryTestBase {

    @Autowired
    DataSource dataSource;

    // 서비스의 확인을 통과한 뒤 DB 제약에 걸리는 경우
    @Test
    void 저장하는_순간_같은_이름이_먼저_저장되면_거절한다() throws Exception {
        Sql other = sql("""
                insert into category (name, icon, display_order, version, created_at, updated_at)
                values ('Music', 'MUSIC', 5, 0, now(), now())
                """);

        expectError(ConcurrentRequests.duringUncommitted(dataSource, other, () -> create("music")),
                422, "CATEGORY_NAME_DUPLICATED");
        assertThat(adminNames()).containsExactly("공예", "요리", "베이킹", "드로잉·미술", "Music");
    }

    @Test
    void 이름을_바꾸는_순간_겹쳐도_거절한다() throws Exception {
        Sql other = sql("update category set name = '음악', version = 1 where id = 1");

        expectError(ConcurrentRequests.duringUncommitted(dataSource, other, () -> update(2, "음악", false, 0)),
                422, "CATEGORY_NAME_DUPLICATED");
        assertThat(adminNames()).containsExactly("음악", "요리", "베이킹", "드로잉·미술");
    }

    @RepeatedTest(5)
    void 같은_순간에_추가하면_하나만_저장된다() throws Exception {
        List<HttpResponse<String>> responses =
                ConcurrentRequests.together(List.of(() -> create("음악"), () -> create("음악")));

        assertThat(responses).extracting(HttpResponse::statusCode).containsExactlyInAnyOrder(201, 422);
        assertThat(adminNames()).filteredOn("음악"::equals).hasSize(1);
    }

    private static Sql sql(String statement) {
        return connection -> {
            try (var s = connection.createStatement()) {
                s.execute(statement);
            }
        };
    }
}
