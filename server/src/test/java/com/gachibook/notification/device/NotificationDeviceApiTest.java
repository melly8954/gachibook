package com.gachibook.notification.device;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.ConcurrentRequests;
import com.gachibook.support.NotificationApiTestBase;
import java.net.http.HttpResponse;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** 받을 기기의 등록 (009 FR-008, notification-api 3장, research R5, R8) */
class NotificationDeviceApiTest extends NotificationApiTestBase {

    private record Device(long id, String email, String channel, String address) {
    }

    @BeforeEach
    void member() {
        newMember(GUEST);
    }

    private List<Device> devices() {
        return jdbc.sql("""
                select d.id, m.email, d.channel, d.address from notification_device d
                  join member_session s on s.id = d.session_id join member m on m.id = s.member_id order by d.id""")
                .query(Device.class).list();
    }

    @Test
    void 되풀이해_등록해도_하나이고_새_주소로_바뀐다() throws Exception {
        App app = again(GUEST);
        expectNull(registerApp(app, token("a")));
        List<Device> first = devices();
        expectNull(registerApp(app, token("a")));
        assertThat(devices()).isEqualTo(first).extracting(Device::channel).containsExactly("APP");

        expectNull(registerApp(app, token("b")));
        assertThat(devices()).extracting(Device::address).containsExactly(token("b"));
    }

    @Test
    void 브라우저는_영역마다_하나씩_등록한다() throws Exception {
        host();
        Web web = browser(EMAIL, true);
        expectNull(registerBrowser(web, BROWSER, endpoint("guest")));
        expectNull(registerBrowser(web, HOST_BROWSER, endpoint("host")));

        assertThat(devices()).extracting(Device::channel).containsExactly("CUSTOMER_WEB", "HOST_WEB");
        expectOk(web.logout());
        assertThat(devices()).isEmpty();
    }

    @Test
    void 같은_주소는_마지막에_로그인한_회원의_것이다() throws Exception {
        newMember("b@example.com");
        App first = again(GUEST);
        App second = again("b@example.com");
        expectOk(registerApp(first, token("a")));
        expectOk(registerApp(second, token("mine")));
        expectOk(registerApp(second, token("a")));

        assertThat(devices()).hasSize(1).extracting(Device::email).containsExactly("b@example.com");
    }

    @Test
    void 동시에_등록해도_하나만_남는다() throws Exception {
        App first = again(GUEST);
        App second = again(GUEST);
        List<HttpResponse<String>> responses = ConcurrentRequests.together(List.<Callable<HttpResponse<String>>>of(
                () -> registerApp(first, token("a")), () -> registerApp(first, token("a")),
                () -> registerApp(second, token("a")), () -> registerApp(second, token("a"))));

        assertThat(responses).allMatch(response -> response.statusCode() == 200);
        assertThat(devices()).hasSize(1);
    }

    @Test
    void 앱과_웹은_자기_API만_쓸_수_있다() throws Exception {
        host();
        expectInvalid(registerApp(browser(EMAIL, false), token("a")), "token");
        expectInvalid(registerBrowser(again(EMAIL), BROWSER, endpoint("a")), "endpoint");
        expectInvalid(registerBrowser(again(EMAIL), HOST_BROWSER, endpoint("a")), "endpoint");
        assertThat(devices()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "abc", "ExponentPushToken[]", "ExponentPushToken[a", "ExponentPushToken[a]b",
            "ExponentPushToken[a b]"})
    void 모양이_다른_토큰은_받지_않는다(String token) throws Exception {
        expectInvalid(registerApp(again(GUEST), token), "token");
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://fcm.googleapis.com/fcm/send/a", "https://web.push.apple.com/a",
            "https://wns2-pn1p.notify.windows.com/w/?token=a%2b", "https://updates.push.services.mozilla.com/wpush/v2/a",
            "https://FCM.googleapis.com:443/a"})
    void 브라우저의_푸시_서버만_받는다(String endpoint) throws Exception {
        expectOk(registerBrowser(browser(GUEST, false), BROWSER, endpoint));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "abc", "http://fcm.googleapis.com/a", "https://localhost/a", "https://127.0.0.1/a",
            "https://10.0.0.1/a", "https://[::1]/a", "https://example.com/a", "https://fcm.googleapis.com.example.com/a",
            "https://evilfcm.googleapis.com/a", "https://push.apple.com/a", "https://evilpush.apple.com/a",
            "https://fcm.googleapis.com@example.com/a", "https://user@fcm.googleapis.com/a",
            "https://fcm.googleapis.com:8443/a", "https://example.com/#fcm.googleapis.com", "//fcm.googleapis.com/a"})
    void 다른_주소는_받지_않는다(String endpoint) throws Exception {
        expectInvalid(registerBrowser(browser(GUEST, false), BROWSER, endpoint), "endpoint");
        assertThat(devices()).isEmpty();
    }

    @Test
    void 너무_긴_주소와_쓸_수_없는_키는_받지_않는다() throws Exception {
        Web web = browser(GUEST, false);
        expectInvalid(registerBrowser(web, BROWSER, endpoint("a".repeat(1000))), "endpoint");
        for (String key : List.of("", "!!", "BCVx", "A" + P256DH.substring(1),
                P256DH.substring(0, 80) + "AAAAAAA")) {
            expectInvalid(web.put(BROWSER, body(Map.of("endpoint", endpoint("a"), "p256dh", key, "auth", AUTH_SECRET))),
                    "p256dh");
        }
        for (String auth : List.of("", "!!", "BTBZ")) {
            expectInvalid(web.put(BROWSER, body(Map.of("endpoint", endpoint("a"), "p256dh", P256DH, "auth", auth))),
                    "auth");
        }
        expectInvalid(web.put(BROWSER, body(Collections.emptyMap())), "endpoint", "p256dh", "auth");
    }

    @Test
    void 공개_키를_넣지_않은_환경이면_null이다() throws Exception {
        assertThat(expectOk(again(GUEST).get(PUBLIC_KEY)).get("publicKey").isNull()).isTrue();
    }
}
