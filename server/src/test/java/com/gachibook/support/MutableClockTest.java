package com.gachibook.support;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.probe.ProbeItem;
import com.gachibook.support.probe.ProbeItemRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class MutableClockTest extends ApiTestBase {

    @Autowired
    Clock serverClock;

    @Autowired
    ProbeItemRepository items;

    @Test
    void 바꾼_시각을_서버가_쓴다() {
        clock.setTo(LocalDateTime.of(2027, 1, 15, 0, 0));

        assertThat(LocalDate.now(serverClock)).isEqualTo(LocalDate.of(2027, 1, 15));
        assertThat(items.save(new ProbeItem("새해")).getCreatedAt()).isEqualTo(Instant.parse("2027-01-14T15:00:00Z"));
    }

    @Test
    void 되돌리면_실제_시각이다() {
        clock.setTo(LocalDateTime.of(2027, 1, 15, 0, 0));
        clock.reset();

        assertThat(serverClock.instant()).isBetween(Instant.now().minusSeconds(60), Instant.now().plusSeconds(1));
    }
}
