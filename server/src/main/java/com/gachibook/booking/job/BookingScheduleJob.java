package com.gachibook.booking.job;

import com.gachibook.booking.core.BookingRepository;
import java.time.Clock;
import java.util.List;
import java.util.function.LongConsumer;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 시간이 된 예약의 자동 거절과 완료 (008 FR-005, FR-008, research R7) */
@Component
public class BookingScheduleJob {

    private static final Logger log = LoggerFactory.getLogger(BookingScheduleJob.class);

    private final BookingAutoTransition transitions;
    private final BookingRepository bookings;
    private final Clock clock;

    public BookingScheduleJob(BookingAutoTransition transitions, BookingRepository bookings, Clock clock) {
        this.transitions = transitions;
        this.bookings = bookings;
        this.clock = clock;
    }

    /** 한 번 처리. 한 건이 실패해도 나머지는 계속하고, 실패했거나 다른 요청이 잠근 건은 다음 번에 다시 한다 */
    @Scheduled(cron = "${gachibook.booking.auto-transition-cron}")
    @SchedulerLock(name = "booking-auto-transition", lockAtMostFor = "PT30M", lockAtLeastFor = "PT1M")
    public void run() {
        runEach("자동 거절", bookings.findExpiredIds(clock.instant()), transitions::expire);
        runEach("완료", bookings.findCompletableIds(clock.instant()), transitions::complete);
    }

    private static void runEach(String name, List<Long> ids, LongConsumer transition) {
        for (long id : ids) {
            try {
                transition.accept(id);
            } catch (RuntimeException e) {
                // DB 오류의 문장에는 개인정보가 들어 있을 수 있어 종류만 남김 (012 FR-005)
                log.error("예약 {} {} 실패: {}", id, name, e.getClass().getName());
            }
        }
    }
}
