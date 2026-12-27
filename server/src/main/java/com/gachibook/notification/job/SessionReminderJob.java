package com.gachibook.notification.job;

import com.gachibook.common.time.ClockConfig;
import java.time.Clock;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 회차 전날 안내 (009 FR-001, research R10) */
@Component
public class SessionReminderJob {

    private static final Logger log = LoggerFactory.getLogger(SessionReminderJob.class);

    private static final LocalTime FROM = LocalTime.of(10, 0);
    // 늦게 켜진 서버가 오후나 밤에 보내지 않게 함
    private static final LocalTime UNTIL = LocalTime.NOON;

    private final TimedNotificationTargets targets;
    private final TimedNotificationService service;
    private final Clock clock;

    public SessionReminderJob(TimedNotificationTargets targets, TimedNotificationService service, Clock clock) {
        this.targets = targets;
        this.service = service;
        this.clock = clock;
    }

    /** 내일 시작하는 회차마다 하나씩. 한 건이 실패해도 나머지는 계속하고, 실패한 것은 다음 번에 다시 한다 */
    @Scheduled(cron = "${gachibook.notification.session-reminder-cron}", zone = "Asia/Seoul")
    @SchedulerLock(name = "session-reminder", lockAtMostFor = "PT30M", lockAtLeastFor = "PT1M")
    public void run() {
        ZonedDateTime now = clock.instant().atZone(ClockConfig.KST);
        if (now.toLocalTime().isBefore(FROM) || !now.toLocalTime().isBefore(UNTIL)) {
            return;
        }
        for (TimedNotificationTargets.Session session : targets.findSessionsOn(now.toLocalDate().plusDays(1))) {
            try {
                service.remind(session.bookingId(), session.sessionNo());
            } catch (RuntimeException e) {
                // DB 오류의 문장에는 개인정보가 들어 있을 수 있어 종류만 남김 (012 FR-005)
                log.error("예약 {} 전날 안내 실패: {}", session.bookingId(), e.getClass().getName());
            }
        }
    }
}
