package com.gachibook.program;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.support.BookingApiTestBase;
import com.gachibook.support.ConcurrentRequests;
import com.gachibook.support.ConcurrentRequests.Sql;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

/** 비공개와 다른 처리가 겹치는 상황 (011 FR-001, 008 research R2). 어느 쪽이 먼저 끝나도 결과가 맞고 교착이 없다 */
class ProgramHidingRaceTest extends BookingApiTestBase {

    private static final int TIMES = 3;

    private App host;
    private Staff staff;
    private long program;

    @BeforeEach
    void data() throws Exception {
        host = host();
        staff = staff(Role.OPERATIONS);
        program = published(host, singleForm(ConfirmMode.AUTO));
    }

    @RepeatedTest(TIMES)
    void 비공개와_신청() throws Exception {
        App guest = loggedIn(GUEST);
        ProgramSchedule schedule = newSchedule(program, DAY.multipliedBy(5));

        HttpResponse<String> requested = race(() -> request(guest, schedule.getId(), 1));

        if (requested.statusCode() != 201) {
            expectUnavailable(requested);
        }
    }

    @Test
    void 비공개를_기다린_신청은_거절된다() throws Exception {
        App guest = loggedIn(GUEST);
        ProgramSchedule schedule = newSchedule(program, DAY.multipliedBy(5));
        Sql hidden = Sql.of("update program set status = 'PRIVATE', operator_hidden_reason = '사유'");

        expectUnavailable(ConcurrentRequests.duringUncommitted(dataSource, hidden,
                () -> request(guest, schedule.getId(), 1)));
    }

    @RepeatedTest(TIMES)
    void 비공개와_공개() throws Exception {
        expectOk(unpublish(host, program));

        HttpResponse<String> published = race(() -> publish(host, program));

        if (published.statusCode() != 200) {
            expectError(published, 422, "PROGRAM_OPERATOR_HIDDEN");
        }
    }

    @RepeatedTest(TIMES)
    void 비공개와_정지() throws Exception {
        long hostId = memberId(EMAIL);
        Staff other = staff(Role.OPERATIONS);

        expectNull(race(() -> suspend(other, hostId, "사유")));

        assertThat(jdbc.sql("select status from host").query(String.class).single()).isEqualTo("SUSPENDED");
    }

    /** 비공개는 늘 성공하고 프로그램은 비공개로 끝남. 함께 보낸 요청의 응답을 돌려준다 */
    private HttpResponse<String> race(Callable<HttpResponse<String>> other) throws Exception {
        var results = ConcurrentRequests.together(List.of(() -> hide(staff, program, "사유"), other));
        expectNull(results.getFirst());
        assertThat(programValue(program, "status", String.class)).isEqualTo("PRIVATE");
        assertThat(programValue(program, "operator_hidden_reason", String.class)).isEqualTo("사유");
        return results.getLast();
    }

    private void expectUnavailable(HttpResponse<String> response) {
        assertThat(expectError(response, 422, "BOOKING_UNAVAILABLE").at("/details/reason").asString())
                .isEqualTo("PROGRAM_UNAVAILABLE");
        assertThat(count("booking")).isZero();
    }
}
