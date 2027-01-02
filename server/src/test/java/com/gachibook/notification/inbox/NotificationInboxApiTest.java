package com.gachibook.notification.inbox;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.NotificationApiTestBase;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/** 알림함과 푸시 설정 (009 FR-004, FR-005, 시나리오 4·7, notification-api 1·4장) */
class NotificationInboxApiTest extends NotificationApiTestBase {

    private App host;
    private long hostId;

    @BeforeEach
    void data() throws Exception {
        host = host();
        hostId = memberId(EMAIL);
        clearNotifications();
    }

    private List<Long> newNotifications(String inbox, int size) {
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            ids.addFirst(newNotification(hostId, inbox, null));
        }
        return ids;
    }

    private static List<Long> idsOf(JsonNode page) {
        return page.get("items").valueStream().map(item -> item.get("id").asLong()).toList();
    }

    private int unread(String path) throws Exception {
        return expectOk(host.get(path + "/unread-count")).get("count").asInt();
    }

    private HttpResponse<String> read(String path, long id) throws Exception {
        return host.post(path + "/" + id + "/read", "{}");
    }

    private HttpResponse<String> readAll(String path, long lastId) throws Exception {
        return host.post(path + "/read-all", body(Map.of("lastId", lastId)));
    }

    @Test
    void 손님_알림함은_최신순으로_10개씩_이어_준다() throws Exception {
        List<Long> ids = newNotifications("CUSTOMER", 21);
        newNotification(hostId, "HOST", null);
        newNotification(hostId + 1000, "CUSTOMER", null);

        JsonNode first = expectOk(host.get(NOTIFICATIONS));
        assertThat(idsOf(first)).isEqualTo(ids.subList(0, 10));
        assertThat(first.get("totalElements").asInt()).isEqualTo(21);
        // 이어 부르는 사이에 온 알림은 다음 쪽에 섞이지 않음
        newNotification(hostId, "CUSTOMER", null);
        JsonNode second = expectOk(host.get(NOTIFICATIONS + "?cursor=" + first.get("nextCursor").asString()));
        assertThat(idsOf(second)).isEqualTo(ids.subList(10, 20));
        assertThat(second.get("totalElements").isNull()).isTrue();
        JsonNode last = expectOk(host.get(NOTIFICATIONS + "?cursor=" + second.get("nextCursor").asString()));
        assertThat(idsOf(last)).isEqualTo(ids.subList(20, 21));
        assertThat(last.get("nextCursor").isNull()).isTrue();
    }

    @Test
    void 손님은_안_읽은_알림만_이어_볼_수_있다() throws Exception {
        List<Long> ids = new ArrayList<>(newNotifications("CUSTOMER", 13));
        // 첫 쪽과 다음 쪽에서 하나씩 읽음
        for (int index : new int[] {11, 2}) {
            expectOk(read(NOTIFICATIONS, ids.remove(index)));
        }

        JsonNode first = expectOk(host.get(NOTIFICATIONS + "?unread=true"));
        assertThat(idsOf(first)).isEqualTo(ids.subList(0, 10));
        assertThat(first.get("totalElements").asInt()).isEqualTo(11);
        JsonNode last = expectOk(
                host.get(NOTIFICATIONS + "?unread=true&cursor=" + first.get("nextCursor").asString()));
        assertThat(idsOf(last)).isEqualTo(ids.subList(10, 11));
        assertThat(last.get("nextCursor").isNull()).isTrue();
        assertThat(expectOk(host.get(NOTIFICATIONS)).get("totalElements").asInt()).isEqualTo(13);
    }

    @ParameterizedTest
    // Base64가 아닌 값, abc, -1, 너무 큰 수
    @ValueSource(strings = {"%21%21", "YWJj", "LTE", "OTk5OTk5OTk5OTk5OTk5OTk5OTk5"})
    void 읽을_수_없는_커서는_거절한다(String cursor) throws Exception {
        expectError(host.get(NOTIFICATIONS + "?cursor=" + cursor), 400, "BAD_REQUEST");
    }

    @Test
    void 호스트_알림함은_페이지_번호로_준다() throws Exception {
        List<Long> ids = newNotifications("HOST", 11);
        newNotification(hostId, "CUSTOMER", null);

        JsonNode first = expectOk(host.get(HOST_NOTIFICATIONS));
        assertThat(idsOf(first)).isEqualTo(ids.subList(0, 10));
        assertThat(first.get("totalElements").asInt()).isEqualTo(11);
        JsonNode second = expectOk(host.get(HOST_NOTIFICATIONS + "?cursor=" + first.get("nextCursor").asString()));
        assertThat(idsOf(second)).isEqualTo(ids.subList(10, 11));
        assertThat(second.get("nextCursor").isNull()).isTrue();

        expectOk(read(HOST_NOTIFICATIONS, ids.getFirst()));
        JsonNode unread = expectOk(host.get(HOST_NOTIFICATIONS + "?unread=true"));
        assertThat(idsOf(unread)).isEqualTo(ids.subList(1, 11));
        assertThat(unread.get("totalElements").asInt()).isEqualTo(10);
    }

    @Test
    void 행에는_문구와_연결_대상과_읽음이_있다() throws Exception {
        long id = newNotification(hostId, "CUSTOMER", "사유");
        JsonNode item = expectOk(host.get(NOTIFICATIONS)).at("/items/0");
        assertThat(item.propertyNames()).containsExactlyInAnyOrder("id", "kind", "message", "detail", "targetPath",
                "read", "createdAt");
        assertThat(item.get("id").asLong()).isEqualTo(id);
        assertThat(item.get("kind").asString()).isEqualTo("BOOKING_CONFIRMED");
        assertThat(item.get("message").asString()).isEqualTo("예약이 확정됐어요.");
        assertThat(item.get("detail").asString()).isEqualTo("사유");
        assertThat(item.get("targetPath").asString()).isEqualTo("/bookings/1");
        assertThat(item.get("read").asBoolean()).isFalse();
        assertThat(item.get("createdAt").asString()).isEqualTo("2027-01-05T12:00:00+09:00");
    }

    @ParameterizedTest
    @ValueSource(strings = {NOTIFICATIONS, HOST_NOTIFICATIONS})
    void 읽으면_안_읽은_수가_하나_준다(String path) throws Exception {
        String inbox = path.equals(NOTIFICATIONS) ? "CUSTOMER" : "HOST";
        long id = newNotifications(inbox, 3).getFirst();
        newNotification(hostId, inbox.equals("HOST") ? "CUSTOMER" : "HOST", null);
        assertThat(unread(path)).isEqualTo(3);

        assertThat(expectOk(read(path, id)).get("count").asInt()).isEqualTo(2);
        time.advance(Duration.ofMinutes(1));
        assertThat(expectOk(read(path, id)).get("count").asInt()).isEqualTo(2);
        assertThat(expectOk(host.get(path)).at("/items/0/read").asBoolean()).isTrue();
        assertThat(expectOk(host.get(path)).at("/items/1/read").asBoolean()).isFalse();
        // 처음 읽은 시각이 남음
        assertThat(jdbc.sql("select count(*) from notification where read_at = created_at").query(Integer.class)
                .single()).isEqualTo(1);
    }

    @Test
    void 모두_읽음은_화면이_받은_알림까지만_바꾼다() throws Exception {
        long last = newNotifications("CUSTOMER", 3).getFirst();
        newNotification(hostId, "HOST", null);
        newNotification(hostId, "CUSTOMER", null);

        assertThat(expectOk(readAll(NOTIFICATIONS, last)).get("count").asInt()).isEqualTo(1);
        assertThat(unread(HOST_NOTIFICATIONS)).isEqualTo(1);
        assertThat(expectOk(host.get(NOTIFICATIONS)).at("/items/0/read").asBoolean()).isFalse();
        expectInvalid(host.post(NOTIFICATIONS + "/read-all", "{}"), "lastId");
    }

    @Test
    void 구십_일이_되면_없는_알림이다() throws Exception {
        long id = newNotification(hostId, "CUSTOMER", null);
        newNotification(hostId, "HOST", null);
        time.advance(DAY.multipliedBy(90).minusSeconds(1));
        host = again(EMAIL);
        assertThat(idsOf(expectOk(host.get(NOTIFICATIONS)))).containsExactly(id);
        assertThat(unread(NOTIFICATIONS)).isEqualTo(1);

        time.advance(Duration.ofSeconds(1));
        JsonNode page = expectOk(host.get(NOTIFICATIONS));
        assertThat(page.get("items")).isEmpty();
        assertThat(page.get("totalElements").asInt()).isZero();
        assertThat(expectOk(host.get(HOST_NOTIFICATIONS)).get("totalElements").asInt()).isZero();
        assertThat(unread(NOTIFICATIONS)).isZero();
        expectError(read(NOTIFICATIONS, id), 404, "NOT_FOUND");
    }

    @Test
    void 푸시_설정은_처음에_켜져_있고_바꾼_값이_남는다() throws Exception {
        assertThat(expectOk(host.get(SETTINGS)).get("sessionReminderPush").asBoolean()).isTrue();
        assertThat(expectOk(host.get(HOST_SETTINGS)).get("dueSoonPush").asBoolean()).isTrue();

        assertThat(expectOk(host.put(SETTINGS, body(Map.of("sessionReminderPush", false))))
                .get("sessionReminderPush").asBoolean()).isFalse();
        assertThat(expectOk(host.get(SETTINGS)).get("sessionReminderPush").asBoolean()).isFalse();
        // 다른 설정은 그대로
        assertThat(expectOk(host.get(HOST_SETTINGS)).get("dueSoonPush").asBoolean()).isTrue();

        expectOk(host.put(HOST_SETTINGS, body(Map.of("dueSoonPush", false))));
        expectOk(host.put(SETTINGS, body(Map.of("sessionReminderPush", true))));
        assertThat(expectOk(host.get(HOST_SETTINGS)).get("dueSoonPush").asBoolean()).isFalse();
        assertThat(expectOk(host.get(SETTINGS)).get("sessionReminderPush").asBoolean()).isTrue();
        expectInvalid(host.put(SETTINGS, "{}"), "sessionReminderPush");
        expectInvalid(host.put(HOST_SETTINGS, "{}"), "dueSoonPush");
    }
}
