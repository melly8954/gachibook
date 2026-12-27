package com.gachibook.notification.delivery;

import com.gachibook.notification.core.Inbox;
import com.gachibook.notification.core.NotificationKind;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** 발송 행의 SQL. 서버가 여러 대여도 겹쳐 보내지 않게 행을 잠가 나눈다 (009 research R6) */
@Repository
class PushDeliveryRepository {

    /** 아직 발송 행을 만들지 않은 알림 */
    record Waiting(long id, long memberId, Inbox inbox) {
    }

    /** 보낼 때가 된 발송과 그 알림 */
    record Due(long id, long deviceId, int attempts, long notificationId, long memberId, NotificationKind kind,
            String message, String detail, String targetPath, Instant notifiedAt) {
    }

    /** 도착을 확인할 발송 */
    record Ticket(long id, long deviceId, String ticketId, Instant createdAt) {
    }

    // 많은 회원에게 한꺼번에 가므로, 예약 알림을 늦추지 않게 뒤로 미루는 종류 (009 quickstart 4장)
    private static final List<String> LATER_KINDS =
            List.of(NotificationKind.NOTICE.name(), NotificationKind.HOST_NOTICE.name());

    private final JdbcClient jdbc;

    PushDeliveryRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    List<Waiting> lockWaiting(int size) {
        return jdbc.sql("""
                select id, member_id, inbox from notification where push_status = 'WAITING'
                 order by kind in (:laterKinds), id limit :size for update skip locked""")
                .param("laterKinds", LATER_KINDS).param("size", size).query(Waiting.class).list();
    }

    void markQueued(Collection<Long> notificationIds) {
        jdbc.sql("update notification set push_status = 'QUEUED' where id in (:ids)")
                .param("ids", notificationIds).update();
    }

    void create(long notificationId, long deviceId, Instant now) {
        jdbc.sql("""
                insert into push_delivery (notification_id, device_id, status, next_attempt_at, created_at)
                values (:notificationId, :deviceId, 'PENDING', :now, :now)""")
                .param("notificationId", notificationId).param("deviceId", deviceId)
                .param("now", Timestamp.from(now)).update();
    }

    /** 이 길로 보낼 때가 된 발송. 기기가 지워져 길을 알 수 없는 것은 어느 쪽이든 집어 끝낸다 */
    List<Due> lockDue(PushRoute route, Instant now, int size) {
        return jdbc.sql("""
                select p.id, p.device_id, p.attempts, n.id as notification_id, n.member_id, n.kind, n.message, n.detail,
                       n.target_path, n.created_at as notified_at
                  from push_delivery p
                  join notification n on n.id = p.notification_id
                  left join notification_device d on d.id = p.device_id
                 where p.status = 'PENDING' and p.next_attempt_at <= :now
                   and (d.id is null or (d.channel = 'APP') = :app)
                 order by n.kind in (:laterKinds), p.id limit :size for update of p skip locked""")
                .param("laterKinds", LATER_KINDS)
                .param("now", Timestamp.from(now)).param("app", route == PushRoute.APP).param("size", size)
                .query(Due.class).list();
    }

    Optional<Instant> findNextAttempt(PushRoute route) {
        return jdbc.sql("""
                select p.next_attempt_at from push_delivery p
                  left join notification_device d on d.id = p.device_id
                 where p.status = 'PENDING' and (d.id is null or (d.channel = 'APP') = :app)
                 order by p.next_attempt_at limit 1""")
                .param("app", route == PushRoute.APP).query(Timestamp.class).optional().map(Timestamp::toInstant);
    }

    void startAttempt(Collection<Long> ids, Instant heldUntil) {
        jdbc.sql("update push_delivery set attempts = attempts + 1, next_attempt_at = :heldUntil where id in (:ids)")
                .param("heldUntil", Timestamp.from(heldUntil)).param("ids", ids).update();
    }

    void close(Collection<Long> ids, String status) {
        jdbc.sql("update push_delivery set status = :status where id in (:ids)")
                .param("status", status).param("ids", ids).update();
    }

    // 집어 둔 시간이 지나 다른 발송기가 다시 집었으면 늦은 결과는 버림
    void markSent(PushDelivery delivery, String ticketId, Instant receiptDueAt) {
        jdbc.sql("""
                update push_delivery set status = 'SENT', ticket_id = :ticketId, receipt_due_at = :receiptDueAt
                 where id = :id and status = 'PENDING' and attempts = :attempt""")
                .param("ticketId", ticketId)
                .param("receiptDueAt", receiptDueAt == null ? null : Timestamp.from(receiptDueAt))
                .param("id", delivery.id()).param("attempt", delivery.attempt()).update();
    }

    void markFailed(PushDelivery delivery) {
        jdbc.sql("""
                update push_delivery set status = 'FAILED'
                 where id = :id and status = 'PENDING' and attempts = :attempt""")
                .param("id", delivery.id()).param("attempt", delivery.attempt()).update();
    }

    void retryAt(PushDelivery delivery, Instant nextAttemptAt) {
        jdbc.sql("""
                update push_delivery set next_attempt_at = :nextAttemptAt
                 where id = :id and status = 'PENDING' and attempts = :attempt""")
                .param("nextAttemptAt", Timestamp.from(nextAttemptAt))
                .param("id", delivery.id()).param("attempt", delivery.attempt()).update();
    }

    List<Ticket> findReceiptDue(Instant now, int size) {
        return jdbc.sql("""
                select id, device_id, ticket_id, created_at from push_delivery
                 where receipt_due_at <= :now order by receipt_due_at, id limit :size""")
                .param("now", Timestamp.from(now)).param("size", size).query(Ticket.class).list();
    }

    void closeReceipts(Collection<Long> ids) {
        jdbc.sql("update push_delivery set receipt_due_at = null where id in (:ids)").param("ids", ids).update();
    }

    void postponeReceipts(Collection<Long> ids, Instant dueAt) {
        jdbc.sql("update push_delivery set receipt_due_at = :dueAt where id in (:ids)")
                .param("dueAt", Timestamp.from(dueAt)).param("ids", ids).update();
    }

    /** 외부가 접수한 뒤 전하지 못한 발송 */
    void failReceipts(Collection<Long> ids) {
        jdbc.sql("update push_delivery set status = 'FAILED', receipt_due_at = null where id in (:ids)")
                .param("ids", ids).update();
    }
}
