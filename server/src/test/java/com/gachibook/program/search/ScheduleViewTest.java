package com.gachibook.program.search;

import static com.gachibook.program.search.ScheduleView.Badge.DEADLINE_SOON;
import static com.gachibook.program.search.ScheduleView.Badge.SEATS_LOW;
import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.program.search.ScheduleView.Badge;
import com.gachibook.program.search.ScheduleView.Status;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** 일정의 상태와 임박 표시 (007 FR-001, research R1) */
class ScheduleViewTest {

    private static final Instant NOW = Instant.parse("2027-01-05T03:00:00Z");
    private static final Duration LATER = Duration.ofDays(30);

    @ParameterizedTest
    @CsvSource({
            // 마감 직전과 정각
            "24, PT24H1S, OPEN",
            "24, PT24H, CLOSED",
            "24, PT23H59M59S, CLOSED",
            // 마감 0시간은 시작 직전까지 신청할 수 있음
            "0, PT1S, OPEN",
            "0, PT0S, CLOSED",
            "168, PT168H1S, OPEN",
            "168, PT168H, CLOSED",
    })
    void 마감_시각이_되면_예약_마감이다(int closeHours, Duration untilStart, Status expected) {
        assertThat(view(closeHours, untilStart, 100, 100).status()).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
            "10, 4, false",
            "10, 3, true",
            // 30%보다 많아도 2자리 이하면 임박
            "4, 3, false",
            "4, 2, true",
            "2, 2, true",
            "100, 31, false",
            "100, 30, true",
            "100, 3, true",
            "100, 2, true",
            "2147483647, 2147483647, false",
            "2147483647, 644245095, false",
            "2147483647, 644245094, true",
    })
    void 잔여석이_적으면_정원_마감_임박이다(int capacity, int remaining, boolean low) {
        ScheduleView view = view(24, LATER, capacity, remaining);

        assertThat(view.status()).isEqualTo(Status.OPEN);
        assertThat(view.remainingSeats()).isEqualTo(remaining);
        assertThat(view.badges().contains(SEATS_LOW)).isEqualTo(low);
    }

    @ParameterizedTest
    @CsvSource({"24, PT72H1S, false", "24, PT72H, true", "0, PT48H1S, false", "0, PT48H, true", "0, PT1S, true"})
    void 마감까지_48시간_이내면_일정_마감_임박이다(int closeHours, Duration untilStart, boolean soon) {
        assertThat(view(closeHours, untilStart, 100, 100).badges().contains(DEADLINE_SOON)).isEqualTo(soon);
    }

    @Test
    void 임박_둘_다_해당하면_둘_다_붙는다() {
        assertThat(view(24, Duration.ofHours(48), 10, 1).badges()).containsExactly(SEATS_LOW, DEADLINE_SOON);
    }

    @Test
    void 신청할_수_없는_일정에는_임박_표시가_없다() {
        ScheduleView soldOut = view(24, Duration.ofHours(48), 10, 0);
        assertThat(soldOut.status()).isEqualTo(Status.SOLD_OUT);
        assertThat(soldOut.badges()).containsExactly(Badge.SOLD_OUT);

        ScheduleView closed = view(24, Duration.ofHours(1), 10, 1);
        assertThat(closed.badges()).containsExactly(Badge.CLOSED);
    }

    @Test
    void 만석이면서_마감이면_예약_마감이다() {
        ScheduleView view = view(24, Duration.ofHours(1), 10, 0);

        assertThat(view.status()).isEqualTo(Status.CLOSED);
        assertThat(view.badges()).containsExactly(Badge.CLOSED);
    }

    private static ScheduleView view(int closeHours, Duration untilStart, int capacity, int remaining) {
        return ScheduleView.of(NOW.plus(untilStart), closeHours, capacity, remaining, NOW);
    }
}
