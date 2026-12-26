package com.gachibook.booking.core;

import com.gachibook.common.time.ClockConfig;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Component;

/** 예약 번호 만들기 (008 FR-011, research R8). 신청한 날과 1부터 9999까지 돌아가는 번호를 잇는다 */
@Component
public class BookingNumberGenerator {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("uuMMdd").withZone(ClockConfig.KST);

    private final BookingRepository bookings;

    public BookingNumberGenerator(BookingRepository bookings) {
        this.bookings = bookings;
    }

    /** 예: {@code B-261225-0042} */
    public String next(Instant requestedAt) {
        return "B-%s-%04d".formatted(DATE.format(requestedAt), bookings.nextNumber());
    }
}
