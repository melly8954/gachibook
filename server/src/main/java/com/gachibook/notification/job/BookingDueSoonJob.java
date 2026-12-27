package com.gachibook.notification.job;

import java.time.Clock;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 신청의 처리 기한 임박 알림 (009 FR-001, research R10) */
@Component
public class BookingDueSoonJob {

    private static final Logger log = LoggerFactory.getLogger(BookingDueSoonJob.class);

    private final TimedNotificationTargets targets;
    private final TimedNotificationService service;
    private final Clock clock;

    public BookingDueSoonJob(TimedNotificationTargets targets, TimedNotificationService service, Clock clock) {
        this.targets = targets;
        this.service = service;
        this.clock = clock;
    }

    /** 자동 거절까지 24시간이 남지 않은 신청마다 하나씩. 한 건이 실패해도 나머지는 계속한다 */
    @Scheduled(cron = "${gachibook.notification.due-soon-cron}", zone = "Asia/Seoul")
    @SchedulerLock(name = "booking-due-soon", lockAtMostFor = "PT30M", lockAtLeastFor = "PT1M")
    public void run() {
        for (long bookingId : targets.findDueSoon(clock.instant())) {
            try {
                service.warnDueSoon(bookingId);
            } catch (RuntimeException e) {
                // DB 오류의 문장에는 개인정보가 들어 있을 수 있어 종류만 남김 (012 FR-005)
                log.error("예약 {} 처리 기한 임박 알림 실패: {}", bookingId, e.getClass().getName());
            }
        }
    }
}
