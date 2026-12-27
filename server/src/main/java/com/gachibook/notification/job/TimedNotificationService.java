package com.gachibook.notification.job;

import com.gachibook.booking.core.BookingRepository;
import com.gachibook.booking.core.BookingStatus;
import com.gachibook.notification.core.BookingNotifications;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 시간에 맞춰 만드는 알림 한 건 (009 research R10). 메서드 하나가 트랜잭션 하나다
 *
 * <p>고른 뒤에 취소되거나 처리됐을 수 있어 예약을 잠근 다음 상태를 다시 본다.
 */
@Service
@Transactional
public class TimedNotificationService {

    private final BookingRepository bookings;
    private final BookingNotifications notifications;
    private final Clock clock;

    public TimedNotificationService(BookingRepository bookings, BookingNotifications notifications, Clock clock) {
        this.bookings = bookings;
        this.notifications = notifications;
        this.clock = clock;
    }

    /** 회차 전날 안내 */
    public void remind(long bookingId, int sessionNo) {
        bookings.findForShare(bookingId).filter(booking -> booking.getStatus() == BookingStatus.CONFIRMED)
                .ifPresent(booking -> notifications.sessionTomorrow(booking, sessionNo));
    }

    /** 처리 기한 임박 */
    public void warnDueSoon(long bookingId) {
        bookings.findForShare(bookingId).filter(booking -> booking.isConfirmable(clock.instant()))
                .ifPresent(notifications::dueSoon);
    }
}
