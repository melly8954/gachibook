package com.gachibook.notification.job;

import com.gachibook.notification.core.Notification;
import com.gachibook.notification.core.NotificationRepository;
import java.time.Clock;
import java.time.Instant;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** 보관 기간이 지난 알림의 삭제 (009 FR-004, research R11) */
@Component
public class NotificationCleanupJob {

    private static final int BATCH_SIZE = 1000;

    private final NotificationRepository notifications;
    private final TransactionTemplate transaction;
    private final Clock clock;

    public NotificationCleanupJob(NotificationRepository notifications, TransactionTemplate transaction,
            Clock clock) {
        this.notifications = notifications;
        this.transaction = transaction;
        this.clock = clock;
    }

    /** 나눠서 모두 지우기. 다른 요청이 잠근 알림은 다음 번에 지운다 */
    @Scheduled(cron = "${gachibook.notification.cleanup-cron}", zone = "Asia/Seoul")
    @SchedulerLock(name = "notification-cleanup", lockAtMostFor = "PT30M", lockAtLeastFor = "PT1M")
    public void run() {
        Instant expiredUntil = Notification.expiredUntil(clock.instant());
        int deleted;
        do {
            deleted = transaction.execute(status -> notifications.deleteExpired(expiredUntil, BATCH_SIZE));
        } while (deleted == BATCH_SIZE);
    }
}
