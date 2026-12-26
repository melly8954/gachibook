package com.gachibook.booking.core;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/** 008 research R6의 기한 표 */
class BookingDeadlinesTest {

    private static final Instant FIRST = Instant.parse("2027-01-20T05:00:00Z");
    private static final Instant LAST = Instant.parse("2027-02-10T05:00:00Z");
    private static final BookingDeadlines DEADLINES = new BookingDeadlines(FIRST, LAST);

    @Test
    void 자동_거절은_신청_48시간_뒤와_첫_회차_중_이른_때다() {
        Instant early = Instant.parse("2027-01-10T00:00:00Z");
        assertThat(DEADLINES.rejectDueAt(early)).isEqualTo("2027-01-12T00:00:00Z");
        assertThat(DEADLINES.rejectDueAt(FIRST.minus(Duration.ofHours(48)))).isEqualTo(FIRST);
        assertThat(DEADLINES.rejectDueAt(FIRST.minus(Duration.ofHours(47)))).isEqualTo(FIRST);
    }

    @Test
    void 확정된_뒤의_취소_기한은_손님과_호스트가_다르다() {
        assertThat(DEADLINES.confirmedGuestCancelDueAt()).isEqualTo("2027-01-19T05:00:00Z");
        assertThat(DEADLINES.confirmedHostCancelDueAt()).isEqualTo(FIRST);
    }

    @Test
    void 완료와_노쇼는_마지막_회차에서_센다() {
        assertThat(DEADLINES.completeAt()).isEqualTo(LAST);
        assertThat(DEADLINES.noShowDueAt()).isEqualTo("2027-02-13T05:00:00Z");
        assertThat(BookingDeadlines.noShowWithdrawDueAt(LAST)).isEqualTo("2027-02-17T05:00:00Z");
    }

    @Test
    void 기한_정각부터는_지난_것이다() {
        assertThat(BookingDeadlines.isBefore(FIRST.minusNanos(1000), FIRST)).isTrue();
        assertThat(BookingDeadlines.isBefore(FIRST, FIRST)).isFalse();
    }
}
