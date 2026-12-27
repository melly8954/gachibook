package com.gachibook.notification.core;

import com.gachibook.common.persistence.RecordEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.Duration;
import java.time.Instant;

/**
 * 알림함의 알림 (009 data-model 1장). 읽기에만 쓴다
 *
 * <p>저장은 {@link NotificationRecorder}, 바꾸고 지우는 일은 {@link NotificationRepository}의 SQL이 한다.
 */
@Entity
public class Notification extends RecordEntity {

    // 009 FR-004: 90일이 지난 알림은 보이지 않고 지워짐
    private static final Duration KEEP = Duration.ofDays(90);

    @Column(nullable = false, updatable = false)
    private long memberId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 10)
    private Inbox inbox;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 30)
    private NotificationKind kind;

    @Column(nullable = false, updatable = false, length = 300)
    private String message;

    @Column(length = 500)
    private String detail;

    @Column(nullable = false, updatable = false, length = 200)
    private String targetPath;

    private Instant readAt;

    protected Notification() {
    }

    /** 이 시각까지 만든 알림은 보관 기간이 지났다 */
    public static Instant expiredUntil(Instant now) {
        return now.minus(KEEP);
    }

    public long getMemberId() {
        return memberId;
    }

    public Inbox getInbox() {
        return inbox;
    }

    public NotificationKind getKind() {
        return kind;
    }

    public String getMessage() {
        return message;
    }

    /** 덧붙이는 글. 없거나 개인정보를 지웠으면 null */
    public String getDetail() {
        return detail;
    }

    public String getTargetPath() {
        return targetPath;
    }

    public boolean isRead() {
        return readAt != null;
    }
}
