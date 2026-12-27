package com.gachibook.booking.core;

import com.gachibook.notification.core.BookingNotifications;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 일정 취소에 따른 예약 취소 (006 FR-007, 008 research R6). 프로그램을 배타 잠금한 일정 취소의 트랜잭션에서 부른다 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class ScheduleCancellation {

    private final BookingRepository bookings;
    private final BookingHistoryRepository histories;
    private final BookingNotifications notifications;
    private final Clock clock;

    public ScheduleCancellation(BookingRepository bookings, BookingHistoryRepository histories,
            BookingNotifications notifications, Clock clock) {
        this.bookings = bookings;
        this.histories = histories;
        this.notifications = notifications;
        this.clock = clock;
    }

    /** 그 일정의 활성 예약을 모두 호스트 취소로 바꾸고 같은 사유를 남기기 */
    public void cancelAll(long scheduleId, String reason) {
        // 서로 기다리지 않게 번호 순서로 잠금 (008 research R2)
        List<Booking> locked = bookings.findActiveIdsByScheduleId(scheduleId).stream()
                .map(id -> bookings.findForUpdate(id).orElseThrow()).toList();
        Instant now = clock.instant();
        // 기다리는 사이 손님이 취소했거나 자동으로 거절됐으면 그대로 둠
        locked.stream().filter(booking -> booking.getStatus().isActive())
                .forEach(booking -> {
                    histories.save(booking.cancelWithSchedule(reason, now));
                    notifications.cancelledWithSchedule(booking, reason);
                });
    }
}
