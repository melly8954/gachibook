package com.gachibook.booking.host;

import com.gachibook.booking.core.Booking;
import com.gachibook.booking.core.BookingDeadlines;
import com.gachibook.booking.core.BookingHistoryRepository;
import com.gachibook.booking.core.BookingLock;
import com.gachibook.notification.core.BookingNotifications;
import com.gachibook.program.schedule.ProgramScheduleRepository;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 호스트의 예약 처리 (008 FR-004, FR-010, FR-014). 활동 정지 중이어도 할 수 있다 (005 FR-003)
 *
 * <p>메서드 하나가 예약 한 건의 트랜잭션 하나다. 잠그는 동안 기한이 지날 수 있어 시각은 잠근 뒤에 읽는다.
 */
@Service
@Transactional
public class HostBookingService {

    private final BookingLock lock;
    private final BookingHistoryRepository histories;
    private final ProgramScheduleRepository schedules;
    private final BookingNotifications notifications;
    private final Clock clock;

    public HostBookingService(BookingLock lock, BookingHistoryRepository histories,
            ProgramScheduleRepository schedules, BookingNotifications notifications, Clock clock) {
        this.lock = lock;
        this.histories = histories;
        this.schedules = schedules;
        this.notifications = notifications;
        this.clock = clock;
    }

    /** 신청 확정 */
    public void confirm(long hostMemberId, long id) {
        Booking booking = lock.lockHostedWithProgram(hostMemberId, id);
        histories.save(booking.confirm(clock.instant()));
        notifications.confirmed(booking);
    }

    /** 신청 거절 */
    public void reject(long hostMemberId, long id, String reason) {
        Booking booking = lock.lockHosted(hostMemberId, id);
        histories.save(booking.reject(reason.strip(), clock.instant()));
        notifications.rejected(booking, reason.strip());
    }

    /** 활성 예약 취소 */
    public void cancel(long hostMemberId, long id, String reason) {
        Booking booking = lock.lockHosted(hostMemberId, id);
        histories.save(booking.cancelByHost(reason.strip(), deadlinesOf(booking), clock.instant()));
        notifications.cancelledByHost(booking, reason.strip());
    }

    /** 노쇼 표시 */
    public void markNoShow(long hostMemberId, long id) {
        Booking booking = lock.lockHosted(hostMemberId, id);
        histories.save(booking.markNoShow(deadlinesOf(booking), clock.instant()));
        notifications.noShowMarked(booking);
    }

    /** 노쇼 철회 */
    public void withdrawNoShow(long hostMemberId, long id) {
        Booking booking = lock.lockHosted(hostMemberId, id);
        histories.save(booking.withdrawNoShow(clock.instant()));
        notifications.noShowWithdrawn(booking);
    }

    // 활성 예약이 있거나 첫 회차가 시작된 일정의 일시는 바뀌지 않으므로 일정은 잠그지 않음 (008 research R6)
    private BookingDeadlines deadlinesOf(Booking booking) {
        return BookingDeadlines.of(schedules.findById(booking.getScheduleId()).orElseThrow());
    }
}
