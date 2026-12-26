package com.gachibook.booking.guest;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.program.ConfirmMode;
import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.support.BookingApiTestBase;
import com.gachibook.support.ConcurrentRequests;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/** 손님의 취소와 인원 줄이기 (008 FR-006, FR-015, SC-004) */
class BookingChangeApiTest extends BookingApiTestBase {

    private static final Map<String, ?> NO_REASON = Map.of();
    private static final Duration MOMENT = Duration.ofSeconds(1);

    private App host;
    private App guest;
    private Map<String, Object> form;
    private long program;

    @BeforeEach
    void data() throws Exception {
        host = host();
        guest = loggedIn(GUEST);
        form = singleForm(ConfirmMode.APPROVAL);
        program = published(host, form);
    }

    @Test
    void 확정된_예약은_첫_회차_24시간_전까지_취소한다() throws Exception {
        ProgramSchedule schedule = newSchedule(program, DAY.plus(MOMENT));
        long id = confirmedBooking(GUEST, schedule, 3);
        newMember("b@example.com");
        long late = confirmedBooking("b@example.com", schedule, 1);
        App other = again("b@example.com");

        JsonNode data = expectOk(cancel(guest, id, NO_REASON));
        assertThat(data.get("status").asString()).isEqualTo("CANCELLED_BY_GUEST");
        assertThat(data.get("reason").isNull()).isTrue();
        assertThat(takenSeats(schedule.getId())).isEqualTo(1);

        time.advance(MOMENT);
        assertThat(expectError(cancel(other, late, NO_REASON), 422, "BOOKING_DEADLINE_PASSED").get("details")
                .get("dueAt").asString()).isEqualTo("2027-01-05T12:00:01+09:00");
        assertThat(bookingStatus(late)).isEqualTo("CONFIRMED");
    }

    @Test
    void 신청됨은_24시간_기한과_관계없이_취소한다() throws Exception {
        long id = requestedBooking(GUEST, newSchedule(program, Duration.ofHours(12)), 1);
        expectOk(cancel(guest, id, NO_REASON));
        assertThat(historyOf(id)).containsExactly("STATUS GUEST REQUESTED 1", "STATUS GUEST CANCELLED_BY_GUEST 1");
    }

    @ParameterizedTest
    @ValueSource(strings = {"SCHEDULE_CHANGE", "PERSONAL", "OTHER_PROGRAM", "OTHER"})
    void 고른_사유는_호스트에게_보인다(String code) throws Exception {
        long id = confirmed();
        expectOk(cancel(guest, id, Map.of("reasonCode", code)));

        JsonNode reason = hostBooking(host, id).get("reason");
        assertThat(reason.get("code").asString()).isEqualTo(code);
        assertThat(reason.get("text").isNull()).isTrue();
    }

    @Test
    void 기타에만_짧은_글을_적는다() throws Exception {
        long id = confirmed();
        expectInvalid(cancel(guest, id, reason("PERSONAL", "아파요")), "reasonText");
        expectInvalid(cancel(guest, id, reason(null, "아파요")), "reasonText");
        expectInvalid(cancel(guest, id, reason("OTHER", "가".repeat(101))), "reasonText");
        // 자동 거절에만 쓰는 사유
        expectInvalid(cancel(guest, id, reason("EXPIRED", null)), "reasonCode");
        assertThat(bookingStatus(id)).isEqualTo("CONFIRMED");

        expectOk(cancel(guest, id, reason("OTHER", " " + "가".repeat(100) + " ")));
        assertThat(hostBooking(host, id).get("reason").get("text").asString()).isEqualTo("가".repeat(100));

        long blank = confirmed();
        expectOk(cancel(guest, blank, reason("PERSONAL", "  ")));
        assertThat(historyOf(blank).getLast()).isEqualTo("STATUS GUEST CANCELLED_BY_GUEST 3 PERSONAL");
    }

    @Test
    void 동시에_취소하면_한_번만_처리된다() throws Exception {
        long id = confirmed();

        List<HttpResponse<String>> responses = ConcurrentRequests.together(
                List.of(() -> cancel(guest, id, NO_REASON), () -> cancel(guest, id, NO_REASON)));

        assertThat(responses.stream().map(HttpResponse::statusCode)).containsExactlyInAnyOrder(200, 409);
        HttpResponse<String> second = responses.stream().filter(r -> r.statusCode() == 409).findFirst().orElseThrow();
        assertThat(expectError(second, 409, "ALREADY_PROCESSED").get("details").get("currentStatus").asString())
                .isEqualTo("CANCELLED_BY_GUEST");
        assertThat(historyOf(id)).hasSize(2);
    }

    @Test
    void 인원을_줄이면_신청_당시_가격으로_다시_계산한다() throws Exception {
        ProgramSchedule schedule = newSchedule(program, DAY.multipliedBy(10));
        long id = confirmedBooking(GUEST, schedule, 3);
        expectOk(update(host, program, with(form, "price", 99000)));

        JsonNode data = expectOk(reduce(guest, id, 2, 0));
        assertThat(data.get("people").asInt()).isEqualTo(2);
        assertThat(data.get("estimatedAmount").asLong()).isEqualTo(60000);
        assertThat(data.get("version").asLong()).isEqualTo(1);
        assertThat(data.get("status").asString()).isEqualTo("CONFIRMED");
        assertThat(takenSeats(schedule.getId())).isEqualTo(2);
        assertThat(historyOf(id).getLast()).isEqualTo("PEOPLE GUEST CONFIRMED 2");

        expectError(reduce(guest, id, 1, 0), 409, "CONFLICT_MODIFIED");
        for (int people : new int[] {2, 3, 0}) {
            expectInvalid(reduce(guest, id, people, 1), "people");
        }
        assertThat(bookingValue(id, "people", Integer.class)).isEqualTo(2);
        assertThat(historyOf(id)).hasSize(2);
        assertThat(hostBooking(host, id).get("initialPeople").asInt()).isEqualTo(3);
    }

    @Test
    void 기한이_지나거나_끝난_예약은_줄일_수_없다() throws Exception {
        long late = confirmedBooking(GUEST, newSchedule(program, DAY), 3);
        // 버전도 틀렸지만 기한을 먼저 본다
        expectError(reduce(guest, late, 2, 9), 422, "BOOKING_DEADLINE_PASSED");
        setBookingStatus(late, "COMPLETED");
        expectError(reduce(guest, late, 2, 9), 409, "ALREADY_PROCESSED");
    }

    @Test
    void 처리한_차례대로_이력이_남는다() throws Exception {
        ProgramSchedule schedule = newSchedule(program, DAY.multipliedBy(10));
        long id = expectCreated(request(guest, schedule.getId(), 3)).get("id").asLong();
        time.advance(MOMENT);
        expectOk(reduce(guest, id, 2, 0));
        time.advance(MOMENT);
        expectOk(process(host, id, "confirmation"));
        time.advance(MOMENT);
        expectOk(cancel(guest, id, reason("OTHER", "여행")));

        assertThat(historyOf(id)).containsExactly("STATUS GUEST REQUESTED 3", "PEOPLE GUEST REQUESTED 2",
                "STATUS HOST CONFIRMED 2", "STATUS GUEST CANCELLED_BY_GUEST 2 OTHER 여행");
        assertThat(jdbc.sql("""
                select to_char(created_at at time zone 'Asia/Seoul', 'HH24:MI:SS') from booking_history
                 where booking_id = ? order by id""").param(id).query(String.class).list())
                .containsExactly("12:00:00", "12:00:01", "12:00:02", "12:00:03");
    }

    @Test
    void 남의_예약은_바꿀_수_없다() throws Exception {
        long id = confirmed();
        App other = loggedIn("b@example.com");

        // 예약을 받은 호스트도 손님의 API로는 바꿀 수 없다
        for (App stranger : List.of(other, host)) {
            expectError(cancel(stranger, id, NO_REASON), 404, "NOT_FOUND");
            expectError(reduce(stranger, id, 1, 0), 404, "NOT_FOUND");
        }
        assertThat(bookingStatus(id)).isEqualTo("CONFIRMED");
        assertThat(bookingValue(id, "people", Integer.class)).isEqualTo(3);
        assertThat(historyOf(id)).hasSize(1);
    }

    private long confirmed() {
        return confirmedBooking(GUEST, newSchedule(program, DAY.multipliedBy(10)), 3);
    }

    private static Map<String, Object> reason(String code, String text) {
        Map<String, Object> reason = new LinkedHashMap<>();
        reason.put("reasonCode", code);
        reason.put("reasonText", text);
        return reason;
    }
}
