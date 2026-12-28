package com.gachibook.notification.core;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.booking.job.BookingScheduleJob;
import com.gachibook.program.ConfirmMode;
import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.support.NotificationApiTestBase;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;

/** 예약에 일이 생겼을 때의 알림 (009 FR-001, FR-002, 시나리오 1·2·6). 문구의 모양은 NotificationMessageTest가 확인한다 */
class BookingNotificationTest extends NotificationApiTestBase {

    private static final String TITLE = "4주 도자기 정규반";
    private static final String OTHER = "b@example.com";

    @Autowired
    BookingScheduleJob bookingJob;

    private App host;
    private App guest;
    private long program;
    private ProgramSchedule schedule;

    @BeforeEach
    void data() throws Exception {
        host = host();
        guest = loggedIn(GUEST);
        program = published(host, singleForm(ConfirmMode.APPROVAL));
        // 2027년 1월 15일 (금) 낮 12시
        schedule = newSchedule(program, DAY.multipliedBy(10));
        clearNotifications();
    }

    @AfterEach
    void removeTrigger() {
        jdbc.sql("drop trigger if exists fail_commit on booking").update();
        jdbc.sql("drop function if exists fail_commit").update();
    }

    private Saved only(String email) {
        List<Saved> saved = notificationsOf(email);
        assertThat(saved).hasSize(1);
        assertThat(saved.getFirst().pushStatus()).isEqualTo("WAITING");
        return saved.getFirst();
    }

    private void expectOnly(String email, String inbox, String kind, String message, String detail, String path) {
        Saved saved = only(email);
        assertThat(saved).isEqualTo(new Saved(saved.id(), inbox, kind, message, detail, path, "WAITING"));
    }

    private void expectGuestOnly(long id, String kind, String message, String detail) {
        expectOnly(GUEST, "CUSTOMER", kind, message, detail, "/bookings/" + id);
        assertThat(notificationsOf(EMAIL)).isEmpty();
    }

    private void expectHostOnly(long id, String kind, String message, String detail) {
        String number = bookingValue(id, "booking_number", String.class);
        expectOnly(EMAIL, "HOST", kind, number + " " + message, detail, "/host/bookings/" + id);
        assertThat(notificationsOf(GUEST)).isEmpty();
    }

    @Test
    void 승인_방식의_신청은_처리_기한과_함께_호스트에게_알린다() throws Exception {
        long id = expectCreated(request(guest, schedule.getId(), 2)).get("id").asLong();

        expectHostOnly(id, "BOOKING_REQUESTED", TITLE + " 2027-01-15 12:00에 2명이 신청했어요.",
                "2027-01-07 12:00까지 처리해 주세요.");
    }

    @Test
    void 자동_확정은_호스트에게만_알린다() throws Exception {
        long auto = published(host, singleForm(ConfirmMode.AUTO));
        long id = expectCreated(request(guest, newSchedule(auto, DAY).getId(), 3)).get("id").asLong();

        expectHostOnly(id, "BOOKING_AUTO_CONFIRMED", TITLE + " 2027-01-06 12:00에 3명 예약이 확정됐어요.", null);
    }

    @Test
    void 거절된_신청에는_알림이_없다() throws Exception {
        expectError(request(guest, schedule.getId(), 5), 422, "BOOKING_PEOPLE_LIMIT_EXCEEDED");

        assertThat(count("notification")).isZero();
    }

    @Test
    void 확정() throws Exception {
        long id = requestedBooking(GUEST, schedule, 2);
        expectOk(process(host, id, "confirmation"));

        expectGuestOnly(id, "BOOKING_CONFIRMED", TITLE + " 1월 15일 (금) 오후 12:00 예약이 확정됐어요.", null);
        // 다시 눌러도 하나
        expectError(process(host, id, "confirmation"), 409, "ALREADY_PROCESSED");
        only(GUEST);
    }

    @Test
    void 여러_건_확정은_예약마다_하나다() throws Exception {
        newMember(OTHER);
        long first = requestedBooking(GUEST, schedule, 1);
        long second = requestedBooking(OTHER, schedule, 1);
        expectOk(host.post(HOST_BOOKINGS + "/confirmations", body(Map.of("bookingIds", List.of(first, second)))));

        assertThat(only(GUEST).targetPath()).isEqualTo("/bookings/" + first);
        assertThat(only(OTHER).targetPath()).isEqualTo("/bookings/" + second);
    }

    @Test
    void 거절() throws Exception {
        long id = requestedBooking(GUEST, schedule, 2);
        expectOk(process(host, id, "rejection", " 재료가 떨어졌어요. "));

        expectGuestOnly(id, "BOOKING_REJECTED", TITLE + " 예약이 거절됐어요.", "재료가 떨어졌어요.");
    }

    @Test
    void 자동_거절은_손님에게만_알린다() {
        long id = requestedBooking(GUEST, schedule, 2);
        time.advance(Duration.ofHours(48));
        bookingJob.run();
        bookingJob.run();

        expectGuestOnly(id, "BOOKING_EXPIRED", TITLE + " 예약이 기한 안에 확정되지 않아 거절됐어요.", null);
    }

    @Test
    void 호스트의_취소() throws Exception {
        long id = confirmedBooking(GUEST, schedule, 2);
        expectOk(process(host, id, "cancellation", "몸이 아파요."));

        expectGuestOnly(id, "BOOKING_CANCELLED_BY_HOST", "호스트가 " + TITLE + " 예약을 취소했어요.", "몸이 아파요.");
    }

    @Test
    void 일정_취소는_활성_예약의_손님에게만_알린다() throws Exception {
        newMember(OTHER);
        newMember("c@example.com");
        long confirmed = confirmedBooking(GUEST, schedule, 1);
        long requested = requestedBooking(OTHER, schedule, 1);
        setBookingStatus(requestedBooking("c@example.com", schedule, 1), "CANCELLED_BY_GUEST");
        expectOk(cancelSchedule(host, program, schedule.getId(), "공방 공사", 0));

        expectGuestOnly(confirmed, "SCHEDULE_CANCELLED", TITLE + " 1월 15일 (금) 오후 12:00 일정이 취소됐어요.",
                "공방 공사");
        assertThat(only(OTHER).targetPath()).isEqualTo("/bookings/" + requested);
        assertThat(notificationsOf("c@example.com")).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"SCHEDULE_CHANGE,,일정 변경", "PERSONAL,,개인 사정", "OTHER_PROGRAM,,다른 프로그램 예약", "OTHER,,기타",
            "OTHER,멀어서요,멀어서요", ",,"})
    void 손님의_취소는_고른_사유와_함께_알린다(String code, String text, String detail) throws Exception {
        long id = requestedBooking(GUEST, schedule, 2);
        Map<String, Object> form = new HashMap<>();
        form.put("reasonCode", code);
        form.put("reasonText", text);
        expectOk(cancel(guest, id, form));

        expectHostOnly(id, "BOOKING_CANCELLED_BY_GUEST", "손님이 " + TITLE + " 2027-01-15 12:00 예약을 취소했어요.",
                detail);
    }

    @Test
    void 인원_줄이기() throws Exception {
        long id = confirmedBooking(GUEST, schedule, 3);
        expectOk(reduce(guest, id, 1, 0));

        expectHostOnly(id, "BOOKING_PEOPLE_REDUCED",
                TITLE + " 2027-01-15 12:00 예약 인원이 3명에서 1명으로 줄었어요.", null);
    }

    @Test
    void 완료에는_없고_노쇼와_철회에는_있다() throws Exception {
        long id = confirmedBooking(GUEST, schedule, 1);
        time.advance(DAY.multipliedBy(10));
        bookingJob.run();
        assertThat(bookingStatus(id)).isEqualTo("COMPLETED");
        assertThat(count("notification")).isZero();

        host = again(EMAIL);
        expectOk(process(host, id, "no-show"));
        expectGuestOnly(id, "NO_SHOW_MARKED", TITLE + " 예약이 참여하지 않은 것으로 표시됐어요.", null);

        expectOk(process(host, id, "no-show-withdrawal"));
        assertThat(kindsOf(GUEST)).containsExactly("NO_SHOW_MARKED", "NO_SHOW_WITHDRAWN");
        assertThat(notificationsOf(GUEST).getLast().message()).isEqualTo(TITLE + " 예약의 불참 표시가 철회됐어요.");
    }

    // 009 research R1: 사건이 되돌려지면 알림도 없음
    @Test
    void 확정이_되돌려지면_알림도_없다() throws Exception {
        long id = requestedBooking(GUEST, schedule, 2);
        jdbc.sql("""
                create function fail_commit() returns trigger language plpgsql as $$
                begin raise exception 'fail'; end $$""").update();
        // 저장을 모두 마친 뒤 커밋할 때 실패
        jdbc.sql("""
                create constraint trigger fail_commit after update on booking deferrable initially deferred
                for each row execute function fail_commit()""").update();

        assertThat(process(host, id, "confirmation").statusCode()).isEqualTo(500);

        assertThat(bookingStatus(id)).isEqualTo("REQUESTED");
        assertThat(count("notification")).isZero();
    }

    @Test
    void 탈퇴_유예_중의_노쇼는_철회하면_알림함에_있다() throws Exception {
        long id = confirmedBooking(GUEST, schedule, 1);
        time.advance(DAY.multipliedBy(10));
        bookingJob.run();
        expectOk(withdraw(again(GUEST)));
        expectOk(process(again(EMAIL), id, "no-show"));
        App returned = new App();
        expectOk(cancelWithdrawal(returned, GUEST, PASSWORD));

        assertThat(expectOk(returned.get(NOTIFICATIONS)).at("/items/0/kind").asString()).isEqualTo("NO_SHOW_MARKED");
    }

    @Test
    void 개인정보를_지운_회원에게는_만들지_않는다() throws Exception {
        long guestId = memberId(GUEST);
        long id = confirmedBooking(GUEST, schedule, 1);
        setBookingStatus(id, "COMPLETED");
        jdbc.sql("""
                update member set status = 'DELETED', email = null, password_hash = null, name = null, phone = null,
                                  withdrawn_at = now(), deletion_scheduled_at = now(), deleted_at = now()
                 where id = ?""").param(guestId).update();
        expectOk(process(host, id, "no-show"));

        assertThat(count("notification")).isZero();
    }
}
