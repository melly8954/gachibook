package com.gachibook.support;

import java.net.http.HttpResponse;
import java.sql.Timestamp;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;

/** 알림 테스트의 기반. 알림은 회원과 함께 비워진다 */
public abstract class NotificationApiTestBase extends BookingApiTestBase {

    protected static final String NOTIFICATIONS = "/api/notifications";
    protected static final String HOST_NOTIFICATIONS = "/api/host/notifications";
    protected static final String SETTINGS = "/api/me/notification-settings";
    protected static final String HOST_SETTINGS = "/api/host/notification-settings";

    protected static final String STREAM = NOTIFICATIONS + "/stream";
    protected static final String HOST_STREAM = HOST_NOTIFICATIONS + "/stream";
    protected static final String APP_DEVICE = "/api/notification-devices/app";
    protected static final String BROWSER = "/api/notification-devices/browser";
    protected static final String HOST_BROWSER = "/api/host/notification-devices/browser";
    protected static final String PUBLIC_KEY = "/api/web-push/public-key";

    // RFC 8291의 예시 값. 실제 브라우저의 키가 아님
    protected static final String P256DH =
            "BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4";
    protected static final String AUTH_SECRET = "BTBZMqHH6r4Tts7J_aSIgg"; // gitleaks:allow

    @Autowired
    protected FakePushSender pushes;

    @BeforeEach
    void clearPushes() {
        pushes.clear();
    }

    /** 저장된 알림 */
    public record Saved(long id, String inbox, String kind, String message, String detail, String targetPath,
            String pushStatus) {
    }

    /** 회원이 받은 알림을 받은 순서로 */
    protected List<Saved> notificationsOf(long memberId) {
        return jdbc.sql("""
                select id, inbox, kind, message, detail, target_path, push_status from notification
                 where member_id = ? order by id""").param(memberId).query(Saved.class).list();
    }

    protected List<Saved> notificationsOf(String email) {
        return notificationsOf(memberId(email));
    }

    protected List<String> kindsOf(String email) {
        return notificationsOf(email).stream().map(Saved::kind).toList();
    }

    protected void clearNotifications() {
        jdbc.sql("delete from notification").update();
    }

    /** 사건을 거치지 않고 바로 저장한 안 읽은 알림. 받은 시각은 지금이다 */
    protected long newNotification(long memberId, String inbox, String detail) {
        return jdbc.sql("""
                insert into notification (member_id, inbox, kind, message, detail, target_path, push_status, created_at)
                values (?, ?, 'BOOKING_CONFIRMED', '예약이 확정됐어요.', ?, '/bookings/1', 'WAITING', ?) returning id""")
                .param(memberId).param(inbox).param(detail).param(Timestamp.from(time.instant()))
                .query(Long.class).single();
    }

    protected static String token(String name) {
        return "ExponentPushToken[" + name + "]";
    }

    protected static String endpoint(String name) {
        return "https://fcm.googleapis.com/fcm/send/" + name;
    }

    protected HttpResponse<String> registerApp(Client client, String token) throws Exception {
        return client.put(APP_DEVICE, body(Map.of("token", token)));
    }

    protected HttpResponse<String> registerBrowser(Client client, String path, String endpoint) throws Exception {
        return client.put(path, body(Map.of("endpoint", endpoint, "p256dh", P256DH, "auth", AUTH_SECRET)));
    }

    protected Web browser(String email, boolean remember) throws Exception {
        Web web = new Web();
        expectOk(login(web, email, PASSWORD, remember));
        return web;
    }
}
