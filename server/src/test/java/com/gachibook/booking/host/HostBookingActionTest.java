package com.gachibook.booking.host;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.program.ConfirmMode;
import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.support.BookingApiTestBase;
import com.gachibook.support.ConcurrentRequests;
import com.gachibook.support.ConcurrentRequests.Sql;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/** 호스트의 예약 처리 (008 FR-004, FR-010, FR-014, 005 FR-003) */
class HostBookingActionTest extends BookingApiTestBase {

    private static final Duration HOUR = Duration.ofHours(1);
    private static final Duration MOMENT = Duration.ofSeconds(1);

    private App host;
    private App guest;
    private long program;

    @BeforeEach
    void data() throws Exception {
        host = host();
        guest = loggedIn(GUEST);
        program = published(host, singleForm(ConfirmMode.APPROVAL));
    }

    @Test
    void 신청을_확정한다() throws Exception {
        long id = requestedBooking(GUEST, schedule(DAY.multipliedBy(10)), 2);

        JsonNode data = expectOk(process(host, id, "confirmation"));
        assertThat(data.get("status").asString()).isEqualTo("CONFIRMED");
        assertThat(booking(guest, id).get("status").asString()).isEqualTo("CONFIRMED");
        assertThat(historyOf(id)).containsExactly("STATUS GUEST REQUESTED 2", "STATUS HOST CONFIRMED 2");
        expectProcessed(process(host, id, "confirmation"), "CONFIRMED");
        expectProcessed(process(host, id, "rejection", "사정"), "CONFIRMED");
    }

    @Test
    void 사유를_적어_거절하면_손님에게_보인다() throws Exception {
        ProgramSchedule schedule = schedule(DAY.multipliedBy(10));
        long id = requestedBooking(GUEST, schedule, 2);
        for (String action : List.of("rejection", "cancellation")) {
            expectInvalid(process(host, id, action), "reason");
            expectInvalid(process(host, id, action, "  "), "reason");
            expectInvalid(process(host, id, action, "가".repeat(501)), "reason");
        }

        expectOk(process(host, id, "rejection", "  " + "가".repeat(500) + " "));
        JsonNode reason = booking(guest, id).get("reason");
        assertThat(reason.get("code").isNull()).isTrue();
        assertThat(reason.get("text").asString()).isEqualTo("가".repeat(500));
        assertThat(takenSeats(schedule.getId())).isZero();
        expectProcessed(process(host, id, "cancellation", "사정"), "REJECTED");
    }

    @Test
    void 자동_거절_기한이_지난_신청은_작업이_돌기_전이어도_처리할_수_없다() throws Exception {
        long id = requestedBooking(GUEST, schedule(HOUR), 1);
        time.advance(HOUR);
        host = again(EMAIL);

        for (HttpResponse<String> response : List.of(process(host, id, "confirmation"),
                process(host, id, "rejection", "사정"), process(host, id, "cancellation", "사정"))) {
            assertThat(expectError(response, 422, "BOOKING_DEADLINE_PASSED").get("details").get("dueAt").asString())
                    .isEqualTo("2027-01-05T13:00:00+09:00");
        }
        assertThat(bookingStatus(id)).isEqualTo("REQUESTED");
    }

    @Test
    void 확정한_예약은_첫_회차_직전까지_취소한다() throws Exception {
        ProgramSchedule schedule = schedule(HOUR);
        long id = confirmedBooking(GUEST, schedule, 3);
        newMember("b@example.com");
        long late = confirmedBooking("b@example.com", schedule, 1);
        time.advance(HOUR.minus(MOMENT));
        host = again(EMAIL);

        expectOk(process(host, id, "cancellation", "강사 사정"));
        assertThat(takenSeats(schedule.getId())).isEqualTo(1);
        JsonNode seen = booking(again(GUEST), id);
        assertThat(seen.get("status").asString()).isEqualTo("CANCELLED_BY_HOST");
        assertThat(seen.get("reason").get("text").asString()).isEqualTo("강사 사정");
        assertThat(historyOf(id).getLast()).isEqualTo("STATUS HOST CANCELLED_BY_HOST 3 강사 사정");

        time.advance(MOMENT);
        expectError(process(host, late, "cancellation", "사정"), 422, "BOOKING_DEADLINE_PASSED");
    }

    @Test
    void 노쇼는_72시간_안에_표시하고_7일_안에_철회한다() throws Exception {
        long id = confirmedBooking(GUEST, schedule(HOUR), 1);
        time.advance(HOUR);
        host = again(EMAIL);
        expectProcessed(process(host, id, "no-show"), "CONFIRMED");
        setBookingStatus(id, "COMPLETED");
        expectProcessed(process(host, id, "no-show-withdrawal"), "COMPLETED");

        expectOk(process(host, id, "no-show"));
        assertThat(booking(again(GUEST), id).get("status").asString()).isEqualTo("NO_SHOW");
        expectOk(process(host, id, "no-show-withdrawal"));

        time.advance(Duration.ofHours(72).minus(MOMENT));
        host = again(EMAIL);
        expectOk(process(host, id, "no-show"));
        time.advance(Duration.ofDays(7).minus(MOMENT));
        host = again(EMAIL);
        expectOk(process(host, id, "no-show-withdrawal"));
        assertThat(bookingStatus(id)).isEqualTo("COMPLETED");
        expectError(process(host, id, "no-show"), 422, "BOOKING_DEADLINE_PASSED");
        assertThat(historyOf(id)).containsSubsequence("STATUS HOST NO_SHOW 1", "STATUS HOST COMPLETED 1",
                "STATUS HOST NO_SHOW 1", "STATUS HOST COMPLETED 1");
    }

    @Test
    void 노쇼로_바꾸고_7일이_되면_철회할_수_없다() throws Exception {
        long id = confirmedBooking(GUEST, schedule(HOUR), 1);
        time.advance(HOUR);
        setBookingStatus(id, "NO_SHOW");
        time.advance(Duration.ofDays(7));

        expectError(process(again(EMAIL), id, "no-show-withdrawal"), 422, "BOOKING_DEADLINE_PASSED");
        assertThat(bookingStatus(id)).isEqualTo("NO_SHOW");
    }

    // 005 FR-003, 006 FR-003·FR-012: 이미 받은 예약은 그대로다
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void 정지되거나_비공개해도_받은_예약을_처리할_수_있다(boolean suspended) throws Exception {
        ProgramSchedule schedule = schedule(DAY.multipliedBy(10));
        for (String email : List.of("b@example.com", "c@example.com")) {
            newMember(email);
        }
        long confirmed = requestedBooking(GUEST, schedule, 2);
        long rejected = requestedBooking("b@example.com", schedule, 1);
        long ended = confirmedBooking("c@example.com", schedule, 1);
        setBookingStatus(ended, "COMPLETED");
        if (suspended) {
            suspended(EMAIL);
        } else {
            expectOk(unpublish(host, program));
        }

        assertThat(bookingStatus(confirmed)).isEqualTo("REQUESTED");
        expectOk(process(host, confirmed, "confirmation"));
        expectOk(process(host, rejected, "rejection", "사정"));
        expectOk(process(host, confirmed, "cancellation", "사정"));
        expectOk(process(host, ended, "no-show"));
        expectOk(process(host, ended, "no-show-withdrawal"));
        assertThat(bookingValue(confirmed, "estimated_amount", Long.class)).isEqualTo(60000);
    }

    @Test
    void 기다리는_사이_손님이_취소하면_확정되지_않는다() throws Exception {
        long id = requestedBooking(GUEST, schedule(DAY.multipliedBy(10)), 1);
        Sql cancel = Sql.of("update booking set status = 'CANCELLED_BY_GUEST', version = version + 1");

        expectProcessed(ConcurrentRequests.duringUncommitted(dataSource, cancel,
                () -> process(host, id, "confirmation")), "CANCELLED_BY_GUEST");
        assertThat(historyOf(id)).hasSize(1);
    }

    private ProgramSchedule schedule(Duration after) {
        return newSchedule(program, after);
    }

    private void expectProcessed(HttpResponse<String> response, String status) {
        assertThat(expectError(response, 409, "ALREADY_PROCESSED").get("details").get("currentStatus").asString())
                .isEqualTo(status);
    }
}
