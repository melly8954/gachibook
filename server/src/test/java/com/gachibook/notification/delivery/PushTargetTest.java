package com.gachibook.notification.delivery;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.push.PushResult;
import com.gachibook.support.FakePushSender.Sent;
import com.gachibook.support.NotificationApiTestBase;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** 푸시를 받을 기기 (009 FR-005, FR-008, Edge Cases, research R5) */
class PushTargetTest extends NotificationApiTestBase {

    private static final String OTHER = "b@example.com";

    @Autowired
    PushDispatcher dispatcher;

    private long memberId;

    @BeforeEach
    void data() throws Exception {
        host();
        clearNotifications();
        memberId = memberId(EMAIL);
    }

    private List<String> sentTo() {
        dispatcher.dispatch(PushRoute.APP);
        dispatcher.dispatch(PushRoute.WEB);
        return pushes.takeAll().stream().map(Sent::address).toList();
    }

    private List<String> notified(String inbox) {
        newNotification(memberId, inbox, null);
        return sentTo();
    }

    private App app(String email, String token) throws Exception {
        App app = again(email);
        expectOk(registerApp(app, token));
        return app;
    }

    private String status() {
        return jdbc.sql("select status from push_delivery").query(String.class).single();
    }

    @Test
    void 유효한_로그인의_기기_모두에_영역에_맞게_보낸다() throws Exception {
        app(EMAIL, token("one"));
        app(EMAIL, token("two"));
        Web web = browser(EMAIL, true);
        expectOk(registerBrowser(web, BROWSER, endpoint("guest")));
        expectOk(registerBrowser(web, HOST_BROWSER, endpoint("host")));
        newMember(OTHER);
        app(OTHER, token("other"));

        assertThat(notified("CUSTOMER")).containsExactlyInAnyOrder(token("one"), token("two"), endpoint("guest"));
        assertThat(notified("HOST")).containsExactlyInAnyOrder(token("one"), token("two"), endpoint("host"));
        // 다시 불러도 또 보내지 않음
        assertThat(sentTo()).isEmpty();
    }

    @Test
    void 기기가_없으면_보내지_않고_나중에_등록해도_지난_알림은_가지_않는다() throws Exception {
        assertThat(notified("CUSTOMER")).isEmpty();
        assertThat(notificationsOf(EMAIL).getFirst().pushStatus()).isEqualTo("QUEUED");
        app(EMAIL, token("one"));

        assertThat(sentTo()).isEmpty();
    }

    @Test
    void 로그아웃한_기기에는_보내지_않는다() throws Exception {
        App app = app(EMAIL, token("one"));
        app(EMAIL, token("two"));
        expectOk(app.logout());

        assertThat(notified("CUSTOMER")).containsExactly(token("two"));
    }

    @Test
    void 비밀번호를_바꾸면_바꾼_기기에만_보낸다() throws Exception {
        App app = app(EMAIL, token("one"));
        app(EMAIL, token("two"));
        expectOk(changePassword(app, PASSWORD, NEW_PASSWORD));

        assertThat(notified("CUSTOMER")).containsExactly(token("one"));
    }

    // 기록을 지우는 작업은 하루에 한 번이라 기한이 지난 로그인이 남아 있음
    @Test
    void 기한이_지난_웹_로그인에는_보내지_않는다() throws Exception {
        expectOk(registerBrowser(browser(EMAIL, false), BROWSER, endpoint("day")));
        expectOk(registerBrowser(browser(EMAIL, true), BROWSER, endpoint("kept")));
        time.advance(DAY.minusSeconds(1));
        assertThat(notified("CUSTOMER")).containsExactlyInAnyOrder(endpoint("day"), endpoint("kept"));
        time.advance(Duration.ofSeconds(1));

        assertThat(notified("CUSTOMER")).containsExactly(endpoint("kept"));
        assertThat(count("notification_device")).isEqualTo(2);
    }

    @Test
    void 다른_회원이_등록한_기기에는_새_회원의_알림만_간다() throws Exception {
        app(EMAIL, token("shared"));
        newMember(OTHER);
        app(OTHER, token("shared"));

        assertThat(notified("CUSTOMER")).isEmpty();
        newNotification(memberId(OTHER), "CUSTOMER", null);
        assertThat(sentTo()).containsExactly(token("shared"));
    }

    @Test
    void 다시_보내기를_기다리는_사이_다른_회원에게_옮겨지면_보내지_않는다() throws Exception {
        app(EMAIL, token("shared"));
        pushes.answer(token("shared"), PushResult.retry("500"));
        assertThat(notified("CUSTOMER")).hasSize(1);
        newMember(OTHER);
        app(OTHER, token("shared"));
        time.advance(Duration.ofMinutes(1));

        assertThat(sentTo()).isEmpty();
        assertThat(status()).isEqualTo("SKIPPED");
    }

    @Test
    void 다시_보내기를_기다리는_사이_로그인이_끝나면_보내지_않는다() throws Exception {
        App app = app(EMAIL, token("one"));
        pushes.answer(token("one"), PushResult.retry("500"));
        assertThat(notified("CUSTOMER")).hasSize(1);
        expectOk(app.logout());
        time.advance(Duration.ofMinutes(1));

        assertThat(sentTo()).isEmpty();
        assertThat(status()).isEqualTo("SKIPPED");
    }

    @Test
    void 다시_보내기를_기다리는_사이_같은_회원이_다시_로그인하면_보낸다() throws Exception {
        app(EMAIL, token("one"));
        pushes.answer(token("one"), PushResult.retry("500"));
        assertThat(notified("CUSTOMER")).hasSize(1);
        app(EMAIL, token("one"));
        time.advance(Duration.ofMinutes(1));

        assertThat(sentTo()).containsExactly(token("one"));
    }

    @Test
    void 탈퇴_유예_회원에게는_보내지_않는다() throws Exception {
        App app = app(EMAIL, token("one"));
        expectOk(withdraw(app));

        assertThat(notified("HOST")).isEmpty();
        assertThat(notificationsOf(EMAIL)).hasSize(1);
    }

    @Test
    void 끈_종류는_보내지_않는다() throws Exception {
        app(EMAIL, token("one"));
        newNotification(memberId, "CUSTOMER", null);
        jdbc.sql("update notification set push_status = 'NONE'").update();

        assertThat(sentTo()).isEmpty();
        assertThat(count("push_delivery")).isZero();
    }
}
