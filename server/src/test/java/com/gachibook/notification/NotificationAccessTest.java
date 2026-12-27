package com.gachibook.notification;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.program.ConfirmMode;
import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.support.AnnouncementApiTestBase;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** 알림 API의 권한 (001 FR-016, SC-001). API를 더하면 아래 목록에도 먼저 더한다 */
class NotificationAccessTest extends AnnouncementApiTestBase {

    private record Api(String method, String path, String body) {
    }

    private static List<Api> guestApis() {
        return List.of(new Api("GET", NOTIFICATIONS, null), new Api("GET", NOTIFICATIONS + "/unread-count", null),
                new Api("POST", NOTIFICATIONS + "/{id}/read", "{}"),
                new Api("POST", NOTIFICATIONS + "/read-all", "{\"lastId\":{id}}"), new Api("GET", SETTINGS, null),
                new Api("PUT", SETTINGS, "{\"sessionReminderPush\":false}"), new Api("GET", PUBLIC_KEY, null),
                new Api("PUT", APP_DEVICE, "{\"token\":\"ExponentPushToken[a]\"}"));
    }

    private static List<Api> hostApis() {
        return List.of(new Api("GET", HOST_NOTIFICATIONS, null),
                new Api("GET", HOST_NOTIFICATIONS + "/unread-count", null),
                new Api("POST", HOST_NOTIFICATIONS + "/{id}/read", "{}"),
                new Api("POST", HOST_NOTIFICATIONS + "/read-all", "{\"lastId\":{id}}"),
                new Api("GET", HOST_SETTINGS, null), new Api("PUT", HOST_SETTINGS, "{\"dueSoonPush\":false}"));
    }

    @ParameterizedTest
    @MethodSource("guestApis")
    void 손님_API는_회원만_쓸_수_있다(Api api) throws Exception {
        App guest = loggedIn(GUEST);
        long id = newNotification(memberId(GUEST), "CUSTOMER", null);

        expectError(call(api, id, request -> request), 401, "UNAUTHENTICATED");
        expectError(call(api, id, operatorCookie()), 401, "UNAUTHENTICATED");
        expectUntouched();
        expectOk(call(api, id, bearer(guest)));
    }

    @ParameterizedTest
    @MethodSource("hostApis")
    void 호스트_API는_호스트만_쓰고_정지_중에도_쓸_수_있다(Api api) throws Exception {
        App host = host();
        App guest = loggedIn(GUEST);
        clearNotifications();
        long id = newNotification(memberId(EMAIL), "HOST", null);

        expectError(call(api, id, request -> request), 401, "UNAUTHENTICATED");
        expectError(call(api, id, operatorCookie()), 401, "UNAUTHENTICATED");
        expectError(call(api, id, bearer(guest)), 403, "FORBIDDEN");
        expectUntouched();
        setHostStatus(EMAIL, "SUSPENDED");
        expectOk(call(api, id, bearer(host)));
    }

    @Test
    void 일정_안내는_그_일정의_호스트만_쓰고_정지_중에도_쓸_수_있다() throws Exception {
        App host = host();
        App guest = loggedIn(GUEST);
        long program = published(host, singleForm(ConfirmMode.APPROVAL));
        ProgramSchedule schedule = newSchedule(program, DAY.multipliedBy(10));
        requestedBooking(GUEST, schedule, 1);
        App other = approvedHost("other-host@example.com", "나무와손");
        String path = announcementsOf(program, schedule.getId());

        for (Api api : List.of(new Api("GET", path, null), new Api("POST", path, "{\"content\":\"안내\"}"))) {
            expectError(call(api, 0, request -> request), 401, "UNAUTHENTICATED");
            expectError(call(api, 0, operatorCookie()), 401, "UNAUTHENTICATED");
            expectError(call(api, 0, bearer(guest)), 403, "FORBIDDEN");
            expectError(call(api, 0, bearer(other)), 404, "NOT_FOUND");
        }
        assertThat(count("schedule_announcement")).isZero();
        setHostStatus(EMAIL, "SUSPENDED");
        expectOk(host.get(path));
        assertThat(announce(host, program, schedule.getId(), "안내").statusCode()).isEqualTo(201);
    }

    // 웹 로그인만 쓸 수 있어 앱으로 부르는 위의 목록과 나눔
    @Test
    void 브라우저_등록도_영역에_맞는_회원만_쓸_수_있다() throws Exception {
        host();
        newMember(GUEST);
        expectError(registerBrowser(new Web(), BROWSER, endpoint("a")), 401, "UNAUTHENTICATED");
        expectError(registerBrowser(new Web(), HOST_BROWSER, endpoint("a")), 401, "UNAUTHENTICATED");
        Web guest = browser(GUEST, false);
        expectOk(registerBrowser(guest, BROWSER, endpoint("a")));
        expectError(registerBrowser(guest, HOST_BROWSER, endpoint("b")), 403, "FORBIDDEN");
        assertThat(count("notification_device")).isEqualTo(1);
        setHostStatus(EMAIL, "SUSPENDED");
        expectOk(registerBrowser(browser(EMAIL, false), HOST_BROWSER, endpoint("b")));
    }

    @Test
    void 남의_알림과_다른_알림함의_알림은_없는_것이다() throws Exception {
        App host = host();
        App guest = loggedIn(GUEST);
        clearNotifications();
        long customer = newNotification(memberId(EMAIL), "CUSTOMER", null);
        long hosted = newNotification(memberId(EMAIL), "HOST", null);

        expectError(guest.post(NOTIFICATIONS + "/" + customer + "/read", "{}"), 404, "NOT_FOUND");
        expectError(host.post(NOTIFICATIONS + "/" + hosted + "/read", "{}"), 404, "NOT_FOUND");
        expectError(host.post(HOST_NOTIFICATIONS + "/" + customer + "/read", "{}"), 404, "NOT_FOUND");
        expectError(host.post(NOTIFICATIONS + "/0/read", "{}"), 404, "NOT_FOUND");
        expectOk(guest.post(NOTIFICATIONS + "/read-all", "{\"lastId\":" + hosted + "}"));
        assertThat(expectOk(guest.get(NOTIFICATIONS)).get("items")).isEmpty();
        expectUntouched();
    }

    private void expectUntouched() {
        assertThat(jdbc.sql("select count(*) from notification where read_at is not null").query(Integer.class)
                .single()).isZero();
        assertThat(count("notification_setting")).isZero();
    }

    private UnaryOperator<HttpRequest.Builder> operatorCookie() {
        String token = staff(Role.SUPER_ADMIN).cookie("gb_operator_access");
        return request -> request.header("Cookie", "gb_operator_access=" + token);
    }

    private static UnaryOperator<HttpRequest.Builder> bearer(App app) {
        return request -> request.header("Authorization", "Bearer " + app.accessToken());
    }

    private HttpResponse<String> call(Api api, long id, UnaryOperator<HttpRequest.Builder> login) throws Exception {
        String path = api.path().replace("{id}", Long.toString(id));
        return api.body() == null ? send(api.method(), path, login)
                : sendJson(api.method(), path, login, api.body().replace("{id}", Long.toString(id)));
    }
}
