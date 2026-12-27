package com.gachibook.booking.job;

import com.gachibook.booking.core.Booking;
import com.gachibook.booking.core.BookingDeadlines;
import com.gachibook.booking.core.BookingHistoryRepository;
import com.gachibook.booking.core.BookingRepository;
import com.gachibook.notification.core.BookingNotifications;
import com.gachibook.program.schedule.ProgramScheduleRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 예약 한 건의 자동 처리 (008 research R7). 메서드 하나가 트랜잭션 하나다
 *
 * <p>고른 뒤에 바뀌었을 수 있어 잠근 다음 상태와 기한을 다시 본다. 다른 요청이 잠근 예약은 기다리지 않고 건너뛴다.
 */
@Service
@Transactional
public class BookingAutoTransition {

    private final BookingRepository bookings;
    private final BookingHistoryRepository histories;
    private final ProgramScheduleRepository schedules;
    private final BookingNotifications notifications;
    private final Clock clock;

    public BookingAutoTransition(BookingRepository bookings, BookingHistoryRepository histories,
            ProgramScheduleRepository schedules, BookingNotifications notifications, Clock clock) {
        this.bookings = bookings;
        this.histories = histories;
        this.schedules = schedules;
        this.notifications = notifications;
        this.clock = clock;
    }

    /** 기한 안에 처리되지 않은 신청의 거절 (008 FR-005) */
    public void expire(long id) {
        lock(id).ifPresent(booking -> {
            Instant now = clock.instant();
            if (booking.isExpired(now)) {
                histories.save(booking.expire(now));
                notifications.expired(booking);
            }
        });
    }

    /** 마지막 회차가 시작된 예약의 완료 (008 FR-008) */
    public void complete(long id) {
        lock(id).ifPresent(booking -> {
            BookingDeadlines deadlines =
                    BookingDeadlines.of(schedules.findById(booking.getScheduleId()).orElseThrow());
            Instant now = clock.instant();
            if (booking.isCompletable(deadlines, now)) {
                histories.save(booking.complete(deadlines, now));
            }
        });
    }

    private Optional<Booking> lock(long id) {
        return bookings.lockUnlessLocked(id).flatMap(bookings::findById);
    }
}
