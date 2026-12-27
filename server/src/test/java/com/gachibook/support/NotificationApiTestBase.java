package com.gachibook.support;

import java.sql.Timestamp;
import java.util.List;

/** 알림 테스트의 기반. 알림은 회원과 함께 비워진다 */
public abstract class NotificationApiTestBase extends BookingApiTestBase {

    protected static final String NOTIFICATIONS = "/api/notifications";
    protected static final String HOST_NOTIFICATIONS = "/api/host/notifications";
    protected static final String SETTINGS = "/api/me/notification-settings";
    protected static final String HOST_SETTINGS = "/api/host/notification-settings";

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
}
