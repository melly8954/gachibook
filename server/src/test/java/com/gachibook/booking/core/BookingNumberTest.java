package com.gachibook.booking.core;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.BookingApiTestBase;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** 008 FR-011, research R8 */
class BookingNumberTest extends BookingApiTestBase {

    @Autowired
    BookingNumberGenerator numbers;

    @Test
    void 신청한_날은_한국_시각이고_9999_다음은_1이다() {
        jdbc.sql("select setval('booking_number_seq', 9998)").query(Long.class).single();

        // 한국 시각 2026-12-25 23:59:59와 다음 날 자정
        assertThat(numbers.next(Instant.parse("2026-12-25T14:59:59Z"))).isEqualTo("B-261225-9999");
        assertThat(numbers.next(Instant.parse("2026-12-25T15:00:00Z"))).isEqualTo("B-261226-0001");
    }
}
