package com.gachibook.notification.core;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.support.NotificationApiTestBase;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 호스트 심사와 활동 정지의 알림 (009 FR-001, FR-004) */
class HostNotificationTest extends NotificationApiTestBase {

    private static final String APPLICATION_PATH = "/me/host-application";
    private static final String PROFILE_PATH = "/host/profile";

    private void expectLast(String inbox, String kind, String message, String detail, String path) {
        Saved saved = notificationsOf(EMAIL).getLast();
        assertThat(saved).isEqualTo(new Saved(saved.id(), inbox, kind, message, detail, path, "WAITING"));
    }

    @Test
    void 입점의_반려와_승인은_손님_알림함에_넣는다() throws Exception {
        App app = loggedIn(EMAIL);
        rejected(applied(app, "흙과손"), "소개를 더 적어 주세요.");
        expectLast("CUSTOMER", "HOST_APPLICATION_REJECTED", "호스트 입점 신청이 반려됐어요.", "소개를 더 적어 주세요.",
                APPLICATION_PATH);

        approved(applied(app, "흙과손"));
        expectLast("CUSTOMER", "HOST_APPLICATION_APPROVED", "호스트 입점이 승인됐어요.", null, APPLICATION_PATH);
        assertThat(notificationsOf(EMAIL)).hasSize(2);
    }

    @Test
    void 그만둔_호스트가_다시_승인되면_입점_승인이다() throws Exception {
        App app = host();
        expectOk(resign(app));
        clearNotifications();
        approved(applied(app, "흙과손"));

        assertThat(kindsOf(EMAIL)).containsExactly("HOST_APPLICATION_APPROVED");
    }

    @Test
    void 활동명_변경의_반려와_승인은_호스트_알림함에_넣는다() throws Exception {
        App app = host();
        clearNotifications();
        rejected(nameRequested(app, "흙과나무"), "이미 있는 이름과 비슷해요.");
        expectLast("HOST", "NAME_CHANGE_REJECTED", "활동명 변경 요청이 반려됐어요.", "이미 있는 이름과 비슷해요.",
                PROFILE_PATH);

        approved(nameRequested(app, "흙과바람"));
        expectLast("HOST", "NAME_CHANGE_APPROVED", "활동명 변경이 승인됐어요.", null, PROFILE_PATH);
        assertThat(notificationsOf(EMAIL)).hasSize(2);
    }

    @Test
    void 정지와_해제는_호스트_알림함에_넣는다() throws Exception {
        host();
        clearNotifications();
        suspended(EMAIL);
        expectLast("HOST", "HOST_SUSPENDED", "호스트 활동이 정지됐어요.", "문의에 답하지 않음", PROFILE_PATH);

        expectNull(release(staff(Role.OPERATIONS), memberId(EMAIL)));
        expectLast("HOST", "HOST_RELEASED", "활동 정지가 해제됐어요.", null, PROFILE_PATH);
        assertThat(notificationsOf(EMAIL)).hasSize(2);
    }

    @Test
    void 처리하지_못한_심사에는_알림이_없다() throws Exception {
        long review = applied(loggedIn(EMAIL), "흙과손");
        expectError(approve(staff(Role.OPERATIONS), review, version(review) + 1), 409, "CONFLICT_MODIFIED");

        assertThat(count("notification")).isZero();
    }

    @Test
    void 탈퇴_유예_중의_정지는_철회하면_알림함에_있다() throws Exception {
        expectOk(withdraw(host()));
        clearNotifications();
        suspended(EMAIL);
        App returned = new App();
        expectOk(cancelWithdrawal(returned, EMAIL, PASSWORD));

        List<String> kinds = expectOk(returned.get(HOST_NOTIFICATIONS)).get("items").valueStream()
                .map(item -> item.get("kind").asString()).toList();
        assertThat(kinds).containsExactly("HOST_SUSPENDED");
    }
}
