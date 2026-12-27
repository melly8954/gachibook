package com.gachibook.notice.alert;

import com.gachibook.notice.NoticeRepository;
import java.time.Clock;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 게시 시각이 된 운영 안내 공지의 알림 (010 FR-003, research R9) */
@Component
public class NoticeAlertJob {

    private static final Logger log = LoggerFactory.getLogger(NoticeAlertJob.class);

    private final NoticeRepository notices;
    private final NoticeAlertSender sender;
    private final Clock clock;

    public NoticeAlertJob(NoticeRepository notices, NoticeAlertSender sender, Clock clock) {
        this.notices = notices;
        this.sender = sender;
        this.clock = clock;
    }

    /** 공지마다 한 번씩. 한 건이 실패해도 나머지는 계속하고, 실패한 공지는 다음 번에 다시 한다 */
    @Scheduled(cron = "${gachibook.notice.alert-cron}")
    // 1분마다 도는 작업이 앞의 잠금 때문에 한 번씩 건너뛰지 않게 1분보다 짧게 잡음
    @SchedulerLock(name = "notice-alert", lockAtMostFor = "PT30M", lockAtLeastFor = "PT30S")
    public void run() {
        for (long id : notices.findAlertDueIds(clock.instant())) {
            try {
                sender.send(id);
            } catch (RuntimeException e) {
                // DB 오류의 문장에는 개인정보가 들어 있을 수 있어 종류만 남김 (012 FR-005)
                log.error("공지 {} 알림 실패: {}", id, e.getClass().getName());
            }
        }
    }
}
