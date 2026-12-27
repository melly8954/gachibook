package com.gachibook.booking.link;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.program.ConfirmMode;
import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.support.BookingApiTestBase;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 예약이 있을 때의 프로그램과 일정 (006 FR-001, FR-006, FR-007, FR-010, 008 integration 2장) */
class ProgramBookingRuleTest extends BookingApiTestBase {

    private App host;
    private Map<String, Object> form;
    private long program;
    private ProgramSchedule schedule;

    @BeforeEach
    void data() throws Exception {
        host = host();
        form = singleForm(ConfirmMode.APPROVAL);
        program = published(host, form);
        schedule = newSchedule(program, DAY.multipliedBy(10));
        for (String email : List.of(GUEST, "b@example.com", "c@example.com")) {
            newMember(email);
        }
    }

    @Test
    void 활성_예약이_있으면_장소와_소요_시간을_바꿀_수_없다() throws Exception {
        long id = requestedBooking(GUEST, schedule, 1);
        // 외부 주소 검색이 실패하는 중에도 같은 이유로 답함
        addresses.setFailing(true);
        int calls = addresses.calls();
        expectInvalid(update(host, program, with(form, "roadAddress", SEJONG)), "roadAddress");
        expectInvalid(update(host, program, with(with(form, "roadAddress", SEJONG), "detailAddress", "3층")),
                "roadAddress", "detailAddress");
        assertThat(addresses.calls()).isEqualTo(calls);

        expectInvalid(update(host, program, with(form, "detailAddress", "3층")), "detailAddress");
        expectInvalid(update(host, program, with(form, "detailAddress", null)), "detailAddress");
        expectInvalid(update(host, program, with(form, "durationMinutes", 60)), "durationMinutes");
        expectInvalid(update(host, program, with(form, "roadAddress", null)), "roadAddress");
        assertThat(detail(host, program).get("hasActiveBooking").asBoolean()).isTrue();

        // 나머지는 바꿀 수 있음
        assertThat(expectOk(update(host, program, with(form, "price", 50000))).get("hasActiveBooking").asBoolean())
                .isTrue();

        addresses.setFailing(false);
        setBookingStatus(id, "REJECTED");
        assertThat(detail(host, program).get("hasActiveBooking").asBoolean()).isFalse();
        expectOk(update(host, program, with(with(form, "roadAddress", SEJONG), "durationMinutes", 60)));
    }

    @Test
    void 활성_예약이_있으면_회차_일시를_바꿀_수_없다() throws Exception {
        long id = confirmedBooking(GUEST, schedule, 3);
        Map<String, Object> moved = scheduleForm(DAY.multipliedBy(11));

        expectInvalid(updateSchedule(host, program, schedule.getId(), moved, 0), "sessions");
        expectInvalid(updateSchedule(host, program, schedule.getId(), with(moved, "capacity", 2), 0),
                "sessions", "capacity");
        Map<String, Object> same = with(scheduleForm(DAY.multipliedBy(10)), "capacity", 8);
        assertThat(expectOk(updateSchedule(host, program, schedule.getId(), same, 0)).get("capacity").asInt())
                .isEqualTo(8);

        setBookingStatus(id, "CANCELLED_BY_GUEST");
        expectOk(updateSchedule(host, program, schedule.getId(), moved, 1));
    }

    @Test
    void 정원은_차지한_인원까지만_줄인다() throws Exception {
        requestedBooking(GUEST, schedule, 2);
        confirmedBooking("b@example.com", schedule, 3);
        setBookingStatus(confirmedBooking("c@example.com", schedule, 4), "CANCELLED_BY_HOST");
        long id = schedule.getId();

        JsonNode error = expectError(changeCapacity(host, program, id, 4, 0), 400, "VALIDATION_FAILED");
        assertThat(errorFields(error)).containsExactly("capacity");
        assertThat(error.at("/fieldErrors/0/message").asString()).contains("5명");
        expectInvalid(updateSchedule(host, program, id, with(scheduleForm(DAY.multipliedBy(10)), "capacity", 4), 0),
                "capacity");

        JsonNode changed = expectOk(changeCapacity(host, program, id, 5, 0));
        assertThat(changed.get("takenSeats").asInt()).isEqualTo(5);
        assertThat(changed.get("remainingSeats").asInt()).isZero();
        assertThat(expectOk(changeCapacity(host, program, id, 12, 1)).get("remainingSeats").asInt()).isEqualTo(7);
    }

    @Test
    void 일정과_프로그램에_예약의_수가_보인다() throws Exception {
        ProgramSchedule ended = newSchedule(program, DAY.multipliedBy(11));
        ProgramSchedule empty = newSchedule(program, DAY.multipliedBy(12));
        requestedBooking(GUEST, schedule, 2);
        confirmedBooking("b@example.com", schedule, 3);
        setBookingStatus(requestedBooking("c@example.com", ended, 1), "REJECTED");
        long other = published(host, singleForm(ConfirmMode.APPROVAL));
        requestedBooking(GUEST, newSchedule(other, DAY), 1);
        requestedBooking("b@example.com", newSchedule(other, DAY), 1);

        JsonNode rows = expectOk(host.get(schedulesOf(program))).get("items");
        expectCounts(rows.get(0), schedule, true, false, 5, 1);
        expectCounts(rows.get(1), ended, false, false, 0, 0);
        expectCounts(rows.get(2), empty, false, true, 0, 0);
        expectCounts(expectOk(host.get(schedulesOf(program) + "/" + schedule.getId())), schedule, true, false, 5, 1);
        expectCounts(expectCreated(createSchedule(host, program, scheduleForm(DAY))), null, false, true, 0, 0);

        JsonNode programs = expectOk(host.get(PROGRAMS)).get("items");
        assertThat(programs).hasSize(2);
        for (JsonNode row : programs) {
            assertThat(row.get("pendingBookingCount").asInt()).isEqualTo(row.get("id").asLong() == other ? 2 : 1);
        }
    }

    private static void expectCounts(JsonNode row, ProgramSchedule expected, boolean active, boolean deletable,
            int taken, int pending) {
        if (expected != null) {
            assertThat(row.get("id").asLong()).isEqualTo(expected.getId());
        }
        assertThat(row.get("hasActiveBooking").asBoolean()).isEqualTo(active);
        assertThat(row.get("deletable").asBoolean()).isEqualTo(deletable);
        assertThat(row.get("takenSeats").asInt()).isEqualTo(taken);
        assertThat(row.get("remainingSeats").asInt()).isEqualTo(10 - taken);
        assertThat(row.get("pendingBookingCount").asInt()).isEqualTo(pending);
    }

    @Test
    void 일정을_취소하면_활성_예약만_같은_사유로_취소된다() throws Exception {
        long expired = requestedBooking(GUEST, schedule, 2);
        time.advance(Duration.ofHours(48));
        host = again(EMAIL);
        long confirmed = confirmedBooking("b@example.com", schedule, 1);
        long rejected = requestedBooking("c@example.com", schedule, 1);
        setBookingStatus(rejected, "REJECTED");
        long otherSchedule = confirmedBooking("c@example.com", newSchedule(program, DAY), 1);

        JsonNode cancelled = expectOk(cancelSchedule(host, program, schedule.getId(), " 강사 사정 ", 0));
        assertThat(cancelled.get("status").asString()).isEqualTo("CANCELLED");
        assertThat(cancelled.get("hasActiveBooking").asBoolean()).isFalse();
        assertThat(cancelled.get("deletable").asBoolean()).isFalse();
        assertThat(historyOf(expired).getLast()).isEqualTo("STATUS HOST CANCELLED_BY_HOST 2 강사 사정");
        assertThat(historyOf(confirmed).getLast()).isEqualTo("STATUS HOST CANCELLED_BY_HOST 1 강사 사정");
        assertThat(bookingStatus(rejected)).isEqualTo("REJECTED");
        assertThat(historyOf(rejected)).hasSize(1);
        assertThat(bookingStatus(otherSchedule)).isEqualTo("CONFIRMED");
        assertThat(booking(again(GUEST), expired).at("/reason/text").asString()).isEqualTo("강사 사정");
    }

    @Test
    void 예약을_받은_적이_있는_일정은_지울_수_없다() throws Exception {
        setBookingStatus(requestedBooking(GUEST, schedule, 1), "REJECTED");
        expectError(deleteSchedule(host, program, schedule.getId(), 9), 422, "SCHEDULE_HAS_BOOKING");
        assertThat(count("program_schedule")).isEqualTo(1);
        expectNull(deleteSchedule(host, program, newSchedule(program, DAY).getId(), 0));
    }

    @Test
    void 활성_예약이_있는_프로그램은_지울_수_없다() throws Exception {
        long id = confirmedBooking(GUEST, schedule, 1);
        expectOk(unpublish(host, program));

        JsonNode error = expectError(delete(host, program, 99), 422, "PROGRAM_DELETE_BLOCKED");
        assertThat(error.at("/details/reasons").valueStream().map(JsonNode::asString))
                .containsExactly("ACTIVE_BOOKING");

        setBookingStatus(id, "COMPLETED");
        expectNull(delete(host, program));
        assertThat(booking(again(GUEST), id).at("/program/deleted").asBoolean()).isTrue();
    }

    @Test
    void 받은_예약은_설정을_바꿔도_그대로다() throws Exception {
        long requested = requestedBooking(GUEST, schedule, 3);
        long confirmed = confirmedBooking("b@example.com", schedule, 2);
        Map<String, Object> changed = with(with(with(with(form, "confirmMode", "AUTO"), "maxPartySize", 1),
                "bookingCloseHours", 168), "price", 1000);
        time.advance(DAY.multipliedBy(1));
        host = again(EMAIL);
        expectOk(update(host, program, changed));

        assertThat(bookingStatus(requested)).isEqualTo("REQUESTED");
        expectOk(process(host, requested, "confirmation"));
        expectOk(process(host, confirmed, "cancellation", "사정"));
        assertThat(bookingValue(requested, "estimated_amount", Long.class)).isEqualTo(3L * PRICE);
        assertThat(bookingValue(requested, "people", Integer.class)).isEqualTo(3);
    }
}
