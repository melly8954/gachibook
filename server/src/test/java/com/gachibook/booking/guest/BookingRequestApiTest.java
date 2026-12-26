package com.gachibook.booking.guest;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.program.ConfirmMode;
import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.support.BookingApiTestBase;
import com.gachibook.support.ConcurrentRequests;
import com.gachibook.support.ConcurrentRequests.Sql;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 예약 신청과 신청 화면 (008 FR-001, FR-003, FR-004, FR-013, research R3) */
class BookingRequestApiTest extends BookingApiTestBase {

    private App host;
    private App guest;
    private Map<String, Object> form;
    private long program;
    private ProgramSchedule schedule;

    @BeforeEach
    void data() throws Exception {
        host = host();
        guest = loggedIn(GUEST);
        form = singleForm(ConfirmMode.AUTO);
        program = published(host, form);
        schedule = newSchedule(program, DAY.multipliedBy(10));
    }

    @Test
    void 자동_확정이면_바로_확정된다() throws Exception {
        JsonNode booking = expectCreated(request(guest, schedule.getId(), 2));

        assertThat(booking.get("status").asString()).isEqualTo("CONFIRMED");
        assertThat(booking.get("bookingNumber").asString()).matches("B-270105-\\d{4}");
        assertThat(booking.get("people").asInt()).isEqualTo(2);
        assertThat(booking.get("unitPrice").asInt()).isEqualTo(PRICE);
        assertThat(booking.get("estimatedAmount").asLong()).isEqualTo(60000);
        assertThat(booking.get("rejectDueAt").isNull()).isTrue();
        assertThat(historyOf(booking.get("id").asLong())).containsExactly("STATUS GUEST CONFIRMED 2");
    }

    @Test
    void 호스트_승인이면_신청됨이고_자동_거절_기한이_있다() throws Exception {
        long approval = published(host, with(singleForm(ConfirmMode.APPROVAL), "title", "승인반"));
        JsonNode later = expectCreated(request(guest, newSchedule(approval, DAY.multipliedBy(10)).getId(), 1));
        assertThat(later.get("status").asString()).isEqualTo("REQUESTED");
        assertThat(later.get("rejectDueAt").asString()).isEqualTo("2027-01-07T12:00:00+09:00");

        JsonNode soon = expectCreated(request(guest, newSchedule(approval, DAY).getId(), 1));
        assertThat(soon.get("rejectDueAt").asString()).isEqualTo("2027-01-06T12:00:00+09:00");
    }

    @Test
    void 과정형은_예약_하나로_모든_회차에_참여한다() throws Exception {
        long course = published(host, with(form, "type", "COURSE"));
        ProgramSchedule four = newSchedule(course, DAY.multipliedBy(7), DAY.multipliedBy(14), DAY.multipliedBy(21),
                DAY.multipliedBy(28));

        assertThat(expectCreated(request(guest, four.getId(), 1)).get("sessionStartAts")).hasSize(4);
        assertThat(count("booking")).isEqualTo(1);
    }

    @Test
    void 인원의_범위를_지킨다() throws Exception {
        expectInvalid(request(guest, schedule.getId(), 0), "people");
        expectInvalid(request(guest, schedule.getId(), null), "people");
        JsonNode limit = expectError(request(guest, schedule.getId(), 5), 422, "BOOKING_PEOPLE_LIMIT_EXCEEDED");
        assertThat(limit.get("details").get("maxPartySize").asInt()).isEqualTo(4);

        newMember("b@example.com");
        confirmedBooking("b@example.com", schedule, 8);
        JsonNode seats = expectError(request(guest, schedule.getId(), 3), 422, "BOOKING_CAPACITY_EXCEEDED");
        assertThat(seats.get("details").get("remainingSeats").asInt()).isEqualTo(2);
        expectCreated(request(guest, schedule.getId(), 2));
        assertThat(takenSeats(schedule.getId())).isEqualTo(10);
    }

    @Test
    void 활성_예약은_하나이고_취소한_뒤에는_다시_신청할_수_있다() throws Exception {
        long first = expectCreated(request(guest, schedule.getId(), 1)).get("id").asLong();

        JsonNode error = expectError(request(guest, schedule.getId(), 1), 422, "BOOKING_DUPLICATED");
        assertThat(error.get("details").get("bookingId").asLong()).isEqualTo(first);
        JsonNode formError = expectError(form(guest, schedule.getId()), 422, "BOOKING_DUPLICATED");
        assertThat(formError.get("details").get("bookingId").asLong()).isEqualTo(first);

        setBookingStatus(first, "CANCELLED_BY_GUEST");
        expectCreated(request(guest, schedule.getId(), 1));
    }

    // 일정을 잠그지 않고 저장한 예약이 있어도 DB의 유일 인덱스로 막는다
    @Test
    void 유일_제약에_걸려도_먼저_생긴_예약을_알린다() throws Exception {
        Sql other = Sql.of("""
                insert into booking (booking_number, member_id, schedule_id, status, people, initial_people, unit_price,
                                     estimated_amount, requested_at, last_changed_at, version, created_at, updated_at)
                values ('T-000000-9999', %d, %d, 'CONFIRMED', 1, 1, 0, 0, now(), now(), 0, now(), now())"""
                .formatted(memberId(GUEST), schedule.getId()));

        JsonNode error = expectError(ConcurrentRequests.duringUncommitted(dataSource, other,
                () -> request(guest, schedule.getId(), 1)), 422, "BOOKING_DUPLICATED");
        assertThat(error.get("details").get("bookingId").asLong())
                .isEqualTo(jdbc.sql("select id from booking").query(Long.class).single());
    }

    @Test
    void 자기_프로그램에는_예약할_수_없다() throws Exception {
        expectError(request(host, schedule.getId(), 1), 422, "BOOKING_OWN_PROGRAM");
        expectError(form(host, schedule.getId()), 422, "BOOKING_OWN_PROGRAM");
    }

    @Test
    void 예약_마감_직전까지만_받는다() throws Exception {
        ProgramSchedule soon = newSchedule(program, Duration.ofHours(2));
        expectUnavailable(soon.getId(), "DEADLINE_PASSED");
        ProgramSchedule open = newSchedule(program, Duration.ofHours(2).plusSeconds(1));
        expectOk(form(guest, open.getId()));
        expectCreated(request(guest, open.getId(), 1));
    }

    @Test
    void 취소된_일정과_보이지_않는_프로그램은_받지_않는다() throws Exception {
        ProgramSchedule cancelled = newSchedule(program, DAY);
        cancelSchedule(cancelled);
        expectUnavailable(cancelled.getId(), "SCHEDULE_CANCELLED");

        hideCategory(((Number) form.get("categoryId")).longValue());
        expectUnavailable(schedule.getId(), "PROGRAM_UNAVAILABLE");

        long hidden = published(host, singleForm(ConfirmMode.AUTO));
        long hiddenSchedule = newSchedule(hidden, DAY).getId();
        expectOk(unpublish(host, hidden));
        expectUnavailable(hiddenSchedule, "PROGRAM_UNAVAILABLE");

        jdbc.sql("update program set deleted_at = now() where id = ?").param(hidden).update();
        expectUnavailable(hiddenSchedule, "PROGRAM_UNAVAILABLE");
    }

    @Test
    void 활동하지_않는_호스트의_일정은_받지_않는다() throws Exception {
        for (String status : new String[] {"SUSPENDED", "RESIGNED"}) {
            setHostStatus(EMAIL, status);
            expectUnavailable(schedule.getId(), "PROGRAM_UNAVAILABLE");
        }
        setHostStatus(EMAIL, "ACTIVE");
        jdbc.sql("""
                update member set status = 'WITHDRAWING', withdrawn_at = now(), deletion_scheduled_at = now()
                 where id = ?""").param(memberId(EMAIL)).update();
        expectUnavailable(schedule.getId(), "PROGRAM_UNAVAILABLE");
    }

    @Test
    void 공개한_적이_없거나_없는_일정은_404다() throws Exception {
        long draft = newSchedule(created(host, form), DAY).getId();
        for (long id : new long[] {draft, 0}) {
            expectError(request(guest, id, 1), 404, "NOT_FOUND");
            expectError(form(guest, id), 404, "NOT_FOUND");
        }
        // 자기 것이어도 작성 중이면 신청할 일정이 아님
        expectError(request(host, draft, 1), 404, "NOT_FOUND");
    }

    @Test
    void 바뀐_가격으로는_다시_확인하고_신청한다() throws Exception {
        long id = expectCreated(request(guest, schedule.getId(), 2)).get("id").asLong();
        expectOk(update(host, program, with(form, "price", 40000)));
        assertThat(booking(guest, id).get("estimatedAmount").asLong()).isEqualTo(60000);
        App other = loggedIn("b@example.com");

        JsonNode error = expectError(request(other, schedule.getId(), 1), 422, "BOOKING_PRICE_CHANGED");
        assertThat(error.get("details").get("unitPrice").asInt()).isEqualTo(40000);
        Map<String, Object> changed = with(requestForm(schedule.getId(), 1), "unitPrice", 40000);
        assertThat(expectCreated(other.post(BOOKINGS, body(changed))).get("unitPrice").asInt()).isEqualTo(40000);
    }

    // 여러 이유가 겹치면 바꿀 수 없는 것부터 (research R3)
    @Test
    void 먼저_걸린_이유를_답한다() throws Exception {
        Map<String, Object> wrongPrice = with(requestForm(schedule.getId(), 99), "unitPrice", 1);
        expectError(guest.post(BOOKINGS, body(wrongPrice)), 422, "BOOKING_PRICE_CHANGED");

        confirmedBooking(GUEST, schedule, 1);
        cancelSchedule(schedule);
        expectError(guest.post(BOOKINGS, body(wrongPrice)), 422, "BOOKING_DUPLICATED");
        expectError(host.post(BOOKINGS, body(wrongPrice)), 422, "BOOKING_OWN_PROGRAM");
        App other = loggedIn("b@example.com");
        expectError(other.post(BOOKINGS, body(wrongPrice)), 422, "BOOKING_UNAVAILABLE");
    }

    @Test
    void 기다리는_사이_마감되거나_비공개되면_거절한다() throws Exception {
        ProgramSchedule soon = newSchedule(program, Duration.ofHours(2).plusSeconds(1));
        Sql lock = Sql.of("select * from program_schedule where id = " + soon.getId() + " for update");
        expectError(ConcurrentRequests.duringUncommitted(dataSource, lock,
                connection -> time.advance(Duration.ofSeconds(1)), () -> request(guest, soon.getId(), 1)), 422,
                "BOOKING_UNAVAILABLE");

        Sql hide = Sql.of("update program set status = 'PRIVATE', version = version + 1 where id = " + program);
        expectError(ConcurrentRequests.duringUncommitted(dataSource, hide,
                () -> request(guest, schedule.getId(), 1)), 422, "BOOKING_UNAVAILABLE");
        assertThat(count("booking")).isZero();
    }

    @Test
    void 신청하는_사이_탈퇴한_손님은_로그인하지_않은_것과_같다() throws Exception {
        Sql leave = Sql.of("""
                update member set status = 'WITHDRAWING', withdrawn_at = now(), deletion_scheduled_at = now()
                 where id = """ + " " + memberId(GUEST));

        expectError(ConcurrentRequests.duringUncommitted(dataSource, leave,
                () -> request(guest, schedule.getId(), 1)), 401, "UNAUTHENTICATED");
        assertThat(count("booking")).isZero();
    }

    @Test
    void 신청_화면의_내용() throws Exception {
        newMember("b@example.com");
        confirmedBooking("b@example.com", schedule, 7);

        JsonNode data = expectOk(form(guest, schedule.getId()));
        assertThat(data.propertyNames()).containsExactlyInAnyOrder("programId", "programTitle", "coverImageUrl",
                "hostActivityName", "scheduleId", "sessionStartAts", "roadAddress", "detailAddress", "unitPrice",
                "remainingSeats", "maxPartySize", "selectableMaxPeople", "confirmMode", "guestCancelDueAt",
                "cancellableAfterConfirm");
        assertThat(data.get("programId").asLong()).isEqualTo(program);
        assertThat(data.get("hostActivityName").asString()).isEqualTo("흙과손");
        assertThat(data.get("coverImageUrl").asString()).startsWith("http");
        assertThat(data.get("sessionStartAts").get(0).asString()).isEqualTo("2027-01-15T12:00:00+09:00");
        assertThat(data.get("roadAddress").asString()).isEqualTo(ADDRESS);
        assertThat(data.get("detailAddress").asString()).isEqualTo("2층");
        assertThat(data.get("remainingSeats").asInt()).isEqualTo(3);
        assertThat(data.get("maxPartySize").asInt()).isEqualTo(4);
        assertThat(data.get("selectableMaxPeople").asInt()).isEqualTo(3);
        assertThat(data.get("confirmMode").asString()).isEqualTo("AUTO");
        assertThat(data.get("guestCancelDueAt").asString()).isEqualTo("2027-01-14T12:00:00+09:00");
        assertThat(data.get("cancellableAfterConfirm").asBoolean()).isTrue();

        assertThat(expectOk(form(guest, newSchedule(program, DAY).getId())).get("cancellableAfterConfirm").asBoolean())
                .isFalse();
        confirmedBooking(EMAIL, schedule, 3);
        JsonNode full = expectError(form(guest, schedule.getId()), 422, "BOOKING_CAPACITY_EXCEEDED");
        assertThat(full.get("details").get("remainingSeats").asInt()).isZero();
    }

    private void expectUnavailable(long scheduleId, String reason) throws Exception {
        assertThat(expectError(request(guest, scheduleId, 1), 422, "BOOKING_UNAVAILABLE").get("details").get("reason")
                .asString()).isEqualTo(reason);
        assertThat(expectError(form(guest, scheduleId), 422, "BOOKING_UNAVAILABLE").get("details").get("reason")
                .asString()).isEqualTo(reason);
    }
}
