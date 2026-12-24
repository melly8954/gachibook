package com.gachibook.terms;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.ConcurrentRequests;
import com.gachibook.support.ConcurrentRequests.Sql;
import java.net.http.HttpResponse;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class TermsConcurrencyTest extends TermsTestBase {

    private static final LocalDate EARLIEST = TODAY.plusDays(7);

    @Test
    void 다른_등록이_저장하는_중이면_하나만_저장된다() throws Exception {
        HttpResponse<String> response = ConcurrentRequests.duringUncommitted(dataSource,
                Sql.of(insertSql(SERVICE, 2, EARLIEST)), () -> create(SERVICE, "본문", EARLIEST));

        expectUpcomingExists(response);
    }

    // 번호를 읽은 뒤 저장하기 전에 다른 등록이 끝난 순서
    @Test
    void 조회와_저장_사이에_다른_등록이_끝나도_하나만_저장된다() throws Exception {
        clock.afterNextRead(() -> commitByOther(insertSql(SERVICE, 2, EARLIEST)));

        expectUpcomingExists(create(SERVICE, "본문", EARLIEST));
    }

    @RepeatedTest(5)
    void 같은_순간에_등록하면_하나만_저장된다() throws Exception {
        List<HttpResponse<String>> responses = ConcurrentRequests.together(List.of(
                () -> create(SERVICE, "본문", EARLIEST), () -> create(SERVICE, "본문", EARLIEST)));

        assertThat(responses).extracting(HttpResponse::statusCode).containsExactlyInAnyOrder(201, 422);
        assertThat(count(SERVICE)).isEqualTo(2);
    }

    // 003 SC-002: 확인한 뒤 자정을 넘겨 게시되면 시행일까지 7일이 되지 않음
    @Test
    void 등록하는_사이_자정을_넘기면_시행일_오류다() throws Exception {
        clock.setTo(TODAY.atTime(23, 59, 59));
        clock.afterNextRead(() -> clock.setTo(TODAY.plusDays(1).atStartOfDay()));

        JsonNode error = expectError(create(SERVICE, "본문", EARLIEST), 400, "VALIDATION_FAILED");
        assertThat(error.get("fieldErrors").get(0).get("field").asString()).isEqualTo("effectiveDate");
        assertThat(count(SERVICE)).isEqualTo(1);
    }

    @Test
    void 수정을_기다리는_사이_시행되면_고칠_수_없다() throws Exception {
        long id = insert(SERVICE, 2, TODAY.plusDays(1));

        HttpResponse<String> response = ConcurrentRequests.duringUncommitted(dataSource, lock(id),
                connection -> clock.setTo(TODAY.plusDays(1).atStartOfDay()),
                () -> update(id, "본문", TODAY.plusDays(30), 0));

        expectError(response, 422, "TERMS_ALREADY_EFFECTIVE");
    }

    @Test
    void 삭제를_기다리는_사이_시행되면_지울_수_없다() throws Exception {
        long id = insert(SERVICE, 2, TODAY.plusDays(1));

        HttpResponse<String> response = ConcurrentRequests.duringUncommitted(dataSource, lock(id),
                connection -> clock.setTo(TODAY.plusDays(1).atStartOfDay()), () -> delete(id, 0));

        expectError(response, 422, "TERMS_ALREADY_EFFECTIVE");
        assertThat(count(SERVICE)).isEqualTo(2);
    }

    private void expectUpcomingExists(HttpResponse<String> response) {
        JsonNode error = expectError(response, 422, "TERMS_UPCOMING_EXISTS");
        Long saved = jdbc.queryForObject("select id from terms_version where type = ? and version_no = 2",
                Long.class, SERVICE);
        assertThat(error.get("details").get("upcomingId").asLong()).isEqualTo(saved);
        assertThat(count(SERVICE)).isEqualTo(2);
    }

    private static Sql lock(long id) {
        return Sql.of("select 1 from terms_version where id = " + id + " for update");
    }

    // 요청 스레드에서 불려도 요청의 트랜잭션과 섞이지 않게 연결을 따로 엶
    private void commitByOther(String statement) {
        try (Connection connection = dataSource.getConnection()) {
            Sql.of(statement).run(connection);
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }
}
