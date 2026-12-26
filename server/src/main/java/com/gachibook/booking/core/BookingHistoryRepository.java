package com.gachibook.booking.core;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookingHistoryRepository extends JpaRepository<BookingHistory, Long> {

    /** 그 종류의 마지막 이력. 같은 예약의 이력은 ID 순서다 */
    Optional<BookingHistory> findFirstByBookingIdAndKindOrderByIdDesc(long bookingId, BookingHistory.Kind kind);
}
