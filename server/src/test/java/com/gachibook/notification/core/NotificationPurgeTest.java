package com.gachibook.notification.core;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.member.withdrawal.MemberPurgeJob;
import com.gachibook.member.withdrawal.MemberPurgeService;
import com.gachibook.notification.job.NotificationCleanupJob;
import com.gachibook.program.ConfirmMode;
import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.support.AnnouncementApiTestBase;
import com.gachibook.support.ConcurrentRequests;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

/** 회원의 개인정보를 지울 때의 알림 (004 SC-001, 009 research R2, R11, data-model 7장) */
class NotificationPurgeTest extends AnnouncementApiTestBase {

    private static final String OTHER = "b@example.com";

    @Autowired
    MemberPurgeJob job;

    @Autowired
    MemberPurgeService service;

    @Autowired
    NotificationCleanupJob cleanup;

    private App host;
    private App guest;
    private App other;
    private long program;
    private ProgramSchedule schedule;

    // 손님과 호스트의 글이 서로의 알림에 있고 활성 예약은 없는 상태
    @BeforeEach
    void data() throws Exception {
        host = host();
        guest = loggedIn(GUEST);
        other = loggedIn(OTHER);
        program = published(host, singleForm(ConfirmMode.APPROVAL));
        schedule = newSchedule(program, DAY.multipliedBy(10));
        clearNotifications();
        expectOk(cancel(guest, requestedBooking(GUEST, schedule, 1),
                Map.of("reasonCode", "OTHER", "reasonText", "남궁지움의 사정")));
        expectOk(process(host, requestedBooking(GUEST, schedule, 1), "rejection", "남궁지움 님께"));
        expectOk(cancel(other, requestedBooking(OTHER, schedule, 1),
                Map.of("reasonCode", "OTHER", "reasonText", "다른 손님의 글")));
        expectOk(process(host, requestedBooking(OTHER, schedule, 1), "rejection", "다른 손님께"));
        expectOk(guest.put(SETTINGS, body(Map.of("sessionReminderPush", false))));
        expectOk(host.put(HOST_SETTINGS, body(Map.of("dueSoonPush", false))));
    }

    private List<String> detailsOf(String email) {
        return notificationsOf(email).stream().map(Saved::detail).toList();
    }

    @Test
    void 손님을_지우면_그_손님의_예약에_관한_글만_비운다() throws Exception {
        long guestId = memberId(GUEST);
        assertThat(detailsOf(EMAIL)).containsExactly("남궁지움의 사정", "다른 손님의 글");
        expectOk(withdraw(guest));
        time.advance(Duration.ofDays(7));
        job.run();

        assertThat(notificationsOf(guestId)).isEmpty();
        assertThat(detailsOf(EMAIL)).containsExactly(null, "다른 손님의 글");
        assertThat(detailsOf(OTHER)).containsExactly("다른 손님께");
        assertThat(notificationsOf(EMAIL).getFirst().message()).contains("예약을 취소했어요.");
        assertThat(jdbc.sql("select member_id from notification_setting").query(Long.class).list())
                .containsExactly(memberId(EMAIL));
    }

    @Test
    void 호스트를_지우면_받은_예약에_관한_글을_모두_비운다() throws Exception {
        long hostId = memberId(EMAIL);
        expectOk(unpublish(host, program));
        expectOk(withdraw(host));
        time.advance(Duration.ofDays(7));
        job.run();

        assertThat(notificationsOf(hostId)).isEmpty();
        assertThat(detailsOf(GUEST)).containsExactly((String) null);
        assertThat(detailsOf(OTHER)).containsExactly((String) null);
        assertThat(jdbc.sql("select member_id from notification_setting").query(Long.class).list())
                .containsExactly(memberId(GUEST));
    }

    // 손님이 예약한 적이 있는 일정과 없는 일정에 보낸 안내. 받는 사람은 다른 손님이다
    private long announced(ProgramSchedule target, String content) throws Exception {
        long booking = confirmedBooking(OTHER, target, 1);
        expectCreated(announce(host, program, target.getId(), content));
        return booking;
    }

    @Test
    void 손님을_지우면_그_손님이_예약한_적이_있는_일정의_안내_글을_모두_비운다() throws Exception {
        ProgramSchedule unrelated = newSchedule(program, DAY.multipliedBy(12));
        clearNotifications();
        long shared = announced(schedule, "남궁지움 님과 함께해요");
        long separate = announced(unrelated, "주차가 어려워요");
        expectOk(withdraw(guest));
        time.advance(Duration.ofDays(7));
        job.run();

        host = again(EMAIL);
        other = again(OTHER);
        assertThat(detailsOf(OTHER)).containsExactly(null, "주차가 어려워요");
        assertThat(booking(other, shared).get("announcements")).isEmpty();
        assertThat(contentsOf(booking(other, separate).get("announcements"))).containsExactly("주차가 어려워요");
        JsonNode erased = announcements(host, program, schedule.getId()).get("items");
        assertThat(contentsOf(erased)).containsExactly((String) null);
        assertThat(erased.get(0).get("recipientCount").asInt()).isEqualTo(1);
        assertThat(contentsOf(announcements(host, program, unrelated.getId()).get("items")))
                .containsExactly("주차가 어려워요");
    }

    @Test
    void 호스트를_지우면_보낸_안내를_지우고_받은_알림의_글을_비운다() throws Exception {
        clearNotifications();
        long booking = announced(schedule, "흙과손 남궁지움입니다");
        setBookingStatus(booking, "COMPLETED");
        expectOk(unpublish(host, program));
        expectOk(withdraw(host));
        time.advance(Duration.ofDays(7));
        job.run();

        assertThat(count("schedule_announcement")).isZero();
        assertThat(detailsOf(OTHER)).containsExactly((String) null);
        assertThat(booking(again(OTHER), booking).get("announcements")).isEmpty();
    }

    @RepeatedTest(3)
    void 손님과_호스트를_동시에_지워도_교착이_없다() throws Exception {
        long hostId = memberId(EMAIL);
        long guestId = memberId(GUEST);
        setBookingStatus(announced(schedule, "남궁지움 님과 함께해요"), "COMPLETED");
        expectOk(unpublish(host, program));
        expectOk(withdraw(host));
        expectOk(withdraw(guest));
        time.advance(Duration.ofDays(7));

        ConcurrentRequests.together(List.<Callable<Void>>of(() -> purge(guestId), () -> purge(hostId)));

        assertThat(notificationsOf(guestId)).isEmpty();
        assertThat(notificationsOf(hostId)).isEmpty();
        assertThat(detailsOf(OTHER)).containsExactly(null, null);
        assertThat(count("schedule_announcement")).isZero();
    }

    // 셋 다 여러 알림을 잠그므로 순서가 다르면 서로 기다림
    @RepeatedTest(3)
    void 모두_읽음과_정리와_삭제가_겹쳐도_교착이_없다() throws Exception {
        long guestId = memberId(GUEST);
        for (int i = 0; i < 200; i++) {
            newNotification(memberId(OTHER), "CUSTOMER", null);
            newNotification(guestId, "CUSTOMER", null);
        }
        // 손님이 한 예약에 관한 알림을 다른 회원의 알림 사이에 섞음
        jdbc.sql("""
                update notification set booking_id = (select min(id) from booking where member_id = ?), detail = '글'
                 where member_id = ?""").param(guestId).param(memberId(OTHER)).update();
        expectOk(withdraw(guest));
        time.advance(Duration.ofDays(90));
        long last = newNotification(memberId(OTHER), "CUSTOMER", null);
        App reader = again(OTHER);

        List<Integer> results = ConcurrentRequests.together(List.<Callable<Integer>>of(() -> {
            purge(guestId);
            return 200;
        }, () -> {
            cleanup.run();
            return 200;
        }, () -> readAll(reader, last).statusCode(), () -> readAll(reader, last).statusCode()));

        assertThat(results).containsOnly(200);
        cleanup.run();
        assertThat(jdbc.sql("select id from notification").query(Long.class).list()).containsExactly(last);
    }

    // 노쇼 알림은 삭제의 앞뒤 어느 쪽에 만들어져도 글이 없음
    @RepeatedTest(3)
    void 노쇼_표시와_삭제가_겹쳐도_글이_남지_않는다() throws Exception {
        long guestId = memberId(GUEST);
        long id = confirmedBooking(GUEST, schedule, 1);
        setBookingStatus(id, "COMPLETED");
        expectOk(withdraw(guest));
        time.advance(Duration.ofDays(7));
        App current = again(EMAIL);

        List<Integer> results = ConcurrentRequests.together(List.<Callable<Integer>>of(() -> {
            purge(guestId);
            return 200;
        }, () -> process(current, id, "no-show").statusCode()));

        assertThat(results).containsOnly(200);
        assertThat(notificationsOf(guestId)).allMatch(saved -> saved.detail() == null);
    }

    private HttpResponse<String> readAll(App app, long lastId) throws Exception {
        return app.post(NOTIFICATIONS + "/read-all", body(Map.of("lastId", lastId)));
    }

    private Void purge(long memberId) {
        service.purge(memberId);
        return null;
    }
}
