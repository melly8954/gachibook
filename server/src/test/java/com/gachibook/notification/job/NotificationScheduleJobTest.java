package com.gachibook.notification.job;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.gachibook.common.time.ClockConfig;
import com.gachibook.program.ConfirmMode;
import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.support.ConcurrentRequests;
import com.gachibook.support.ConcurrentRequests.Sql;
import com.gachibook.support.NotificationApiTestBase;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

/** 시간에 맞춰 만드는 알림과 정리 (009 FR-001, FR-004, FR-005, 시나리오 3·8, research R10, R11) */
class NotificationScheduleJobTest extends NotificationApiTestBase {

    private static final Duration MOMENT = Duration.ofSeconds(1);

    @Autowired
    SessionReminderJob reminders;

    @Autowired
    BookingDueSoonJob dueSoon;

    @Autowired
    NotificationCleanupJob cleanup;

    private App host;
    private App guest;
    private long program;

    // 지금은 2027년 1월 5일 낮 12시
    @BeforeEach
    void data() throws Exception {
        host = host();
        guest = loggedIn(GUEST);
        program = published(host, singleForm(ConfirmMode.APPROVAL));
        clearNotifications();
    }

    @AfterEach
    void removeTrigger() {
        jdbc.sql("drop trigger if exists fail_notification on notification").update();
        jdbc.sql("drop function if exists fail_notification").update();
    }

    private static LocalDateTime january(int day, int hour, int minute) {
        return LocalDateTime.of(2027, 1, day, hour, minute);
    }

    private ProgramSchedule scheduleAt(LocalDateTime... startAts) {
        Instant now = time.instant();
        return newSchedule(program, Stream.of(startAts)
                .map(at -> Duration.between(now, at.atZone(ClockConfig.KST).toInstant())).toArray(Duration[]::new));
    }

    private void remindAt(LocalDateTime kst) {
        time.setTo(kst);
        reminders.run();
    }

    private List<String> messagesOf(String email) {
        return notificationsOf(email).stream().map(Saved::message).toList();
    }

    @Test
    void 과정형은_회차마다_전날_오전에_하나씩_알린다() {
        long id = confirmedBooking(GUEST, scheduleAt(january(7, 0, 0), january(7, 23, 59), january(8, 0, 0),
                january(14, 14, 0)), 1);

        remindAt(january(6, 9, 59));
        assertThat(notificationsOf(GUEST)).isEmpty();
        remindAt(january(6, 10, 0));
        reminders.run();
        remindAt(january(6, 11, 50));
        String title = "4주 도자기 정규반";
        assertThat(messagesOf(GUEST)).containsExactly("내일 1월 7일 (목) 오전 12:00에 " + title + " 1회차가 있어요.",
                "내일 1월 7일 (목) 오후 11:59에 " + title + " 2회차가 있어요.");
        assertThat(notificationsOf(GUEST)).allSatisfy(saved -> {
            assertThat(saved.kind()).isEqualTo("SESSION_REMINDER");
            assertThat(saved.detail()).isEqualTo(ADDRESS + " 2층");
            assertThat(saved.targetPath()).isEqualTo("/bookings/" + id);
        });

        // 정오가 지나면 만들지 않음
        remindAt(january(7, 12, 0));
        assertThat(notificationsOf(GUEST)).hasSize(2);
        remindAt(january(7, 11, 50));
        remindAt(january(13, 10, 0));
        assertThat(messagesOf(GUEST).subList(2, 4)).containsExactly(
                "내일 1월 8일 (금) 오전 12:00에 " + title + " 3회차가 있어요.",
                "내일 1월 14일 (목) 오후 2:00에 " + title + " 4회차가 있어요.");
        assertThat(notificationsOf(EMAIL)).isEmpty();
    }

    @Test
    void 전날_안내는_확정된_예약에만_간다() {
        ProgramSchedule schedule = scheduleAt(january(7, 14, 0));
        requestedBooking(GUEST, schedule, 1);
        newMember("b@example.com");
        setBookingStatus(confirmedBooking("b@example.com", schedule, 1), "CANCELLED_BY_GUEST");
        newMember("c@example.com");
        confirmedBooking("c@example.com", schedule, 1);

        remindAt(january(6, 10, 0));

        assertThat(count("notification")).isEqualTo(1);
        assertThat(messagesOf("c@example.com"))
                .containsExactly("내일 1월 7일 (목) 오후 2:00에 4주 도자기 정규반이 있어요.");
    }

    @Test
    void 처리_기한_24시간_전에_하나만_알린다() {
        long id = requestedBooking(GUEST, newSchedule(program, DAY.multipliedBy(10)), 1);
        time.advance(DAY.minus(MOMENT));
        dueSoon.run();
        assertThat(count("notification")).isZero();

        time.advance(MOMENT);
        dueSoon.run();
        dueSoon.run();
        time.advance(Duration.ofHours(1));
        dueSoon.run();
        assertThat(notificationsOf(EMAIL)).hasSize(1);
        Saved saved = notificationsOf(EMAIL).getFirst();
        assertThat(saved.kind()).isEqualTo("BOOKING_DUE_SOON");
        assertThat(saved.detail()).isEqualTo("2027-01-07 12:00까지 처리해 주세요.");
        assertThat(saved.targetPath()).isEqualTo("/host/bookings/" + id);
        assertThat(notificationsOf(GUEST)).isEmpty();
    }

    @Test
    void 신청할_때_이미_24시간_이내면_새_예약_알림의_기한으로_대신한다() throws Exception {
        expectCreated(request(guest, newSchedule(program, Duration.ofHours(20)).getId(), 1));
        expectCreated(request(guest, newSchedule(program, DAY).getId(), 1));
        dueSoon.run();
        time.advance(Duration.ofHours(10));
        dueSoon.run();

        assertThat(kindsOf(EMAIL)).containsExactly("BOOKING_REQUESTED", "BOOKING_REQUESTED");
        assertThat(notificationsOf(EMAIL).getFirst().detail()).isEqualTo("2027-01-06 08:00까지 처리해 주세요.");
    }

    @Test
    void 처리했거나_기한이_지난_신청은_임박을_알리지_않는다() {
        ProgramSchedule schedule = newSchedule(program, DAY.multipliedBy(10));
        setBookingStatus(requestedBooking(GUEST, schedule, 1), "CONFIRMED");
        newMember("b@example.com");
        requestedBooking("b@example.com", schedule, 1);
        time.advance(DAY.multipliedBy(2));
        dueSoon.run();

        assertThat(count("notification")).isZero();
    }

    @Test
    void 만드는_사이에_확정되면_임박을_알리지_않는다() throws Exception {
        long id = requestedBooking(GUEST, newSchedule(program, DAY.multipliedBy(10)), 1);
        time.advance(DAY);

        ConcurrentRequests.duringUncommitted(dataSource,
                Sql.of("update booking set status = 'CONFIRMED' where id = " + id), () -> {
                    dueSoon.run();
                    return null;
                });

        assertThat(count("notification")).isZero();
    }

    @Test
    void 한_건이_실패해도_나머지는_만들고_다음에_다시_한다() {
        long failing = confirmedBooking(GUEST, scheduleAt(january(7, 13, 0)), 1);
        confirmedBooking(GUEST, scheduleAt(january(7, 14, 0)), 1);
        jdbc.sql("""
                create function fail_notification() returns trigger language plpgsql as $$
                begin raise exception 'fail'; end $$""").update();
        jdbc.sql("create trigger fail_notification before insert on notification for each row when (new.booking_id = "
                + failing + ") execute function fail_notification()").update();

        remindAt(january(6, 10, 0));
        assertThat(notificationsOf(GUEST)).hasSize(1);

        removeTrigger();
        remindAt(january(6, 10, 10));
        assertThat(notificationsOf(GUEST)).hasSize(2);
    }

    // 끈 푸시는 알림함에만 들어감
    @Test
    void 끈_종류만_푸시를_보내지_않는다() throws Exception {
        JsonNode mine = expectOk(guest.put(SETTINGS, body(Map.of("sessionReminderPush", false))));
        assertThat(mine.get("sessionReminderPush").asBoolean()).isFalse();
        expectOk(host.put(HOST_SETTINGS, body(Map.of("dueSoonPush", false))));
        confirmedBooking(GUEST, scheduleAt(january(7, 13, 0)), 1);
        long requested = requestedBooking(GUEST, newSchedule(program, DAY.multipliedBy(10)), 1);
        newMember("b@example.com");
        confirmedBooking("b@example.com", scheduleAt(january(7, 13, 0)), 1);
        remindAt(january(6, 10, 0));
        time.setTo(january(6, 12, 0));
        dueSoon.run();
        expectOk(process(again(EMAIL), requested, "confirmation"));

        assertThat(notificationsOf(GUEST)).extracting(Saved::kind, Saved::pushStatus).containsExactly(
                tuple("SESSION_REMINDER", "NONE"),
                tuple("BOOKING_CONFIRMED", "WAITING"));
        assertThat(notificationsOf(EMAIL)).extracting(Saved::kind, Saved::pushStatus)
                .containsExactly(tuple("BOOKING_DUE_SOON", "NONE"));
        assertThat(notificationsOf("b@example.com")).extracting(Saved::pushStatus).containsExactly("WAITING");
    }

    @Test
    void 구십_일이_지난_알림을_나눠_모두_지운다() {
        jdbc.sql("""
                insert into notification (member_id, inbox, kind, message, target_path, push_status, created_at)
                select 1, 'CUSTOMER', 'BOOKING_CONFIRMED', '예약이 확정됐어요.', '/bookings/1', 'QUEUED', ?
                  from generate_series(1, 1001)""").param(Timestamp.from(time.instant())).update();
        time.advance(MOMENT);
        long kept = newNotification(1, "CUSTOMER", null);

        time.advance(DAY.multipliedBy(90).minus(MOMENT));
        cleanup.run();

        assertThat(jdbc.sql("select id from notification").query(Long.class).list()).containsExactly(kept);
    }
}
