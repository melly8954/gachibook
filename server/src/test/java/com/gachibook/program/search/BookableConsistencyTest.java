package com.gachibook.program.search;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.booking.core.BookingSeats;
import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.program.search.ScheduleView.Status;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * 신청 가능한 일정을 고르는 조회식과 서버 코드의 비교 (007 research R2)
 *
 * <p>같은 규칙이 두 곳에 있으므로 결과가 갈라지면 여기서 드러난다.
 */
class BookableConsistencyTest extends ProgramSearchTestBase {

    @Autowired
    ProgramSearchQuery query;

    @Autowired
    BookingSeats seats;

    @Test
    void 조회식이_고른_일정과_코드가_정한_신청_가능이_같다() throws Exception {
        List<Long> open = new ArrayList<>();
        int total = 0;
        App host = host();
        newMember(GUEST);
        newMember("b@example.com");
        Instant now = time.instant();
        for (int closeHours : new int[] {0, 1, 24, 168}) {
            Map<String, Object> form = with(fullForm(), "bookingCloseHours", closeHours);
            long id = published(host, form);
            for (ProgramSchedule schedule : schedulesAround(id, Duration.ofHours(closeHours))) {
                total++;
                int remaining = seats.getRemaining(schedule);
                ScheduleView view = ScheduleView.of(schedule.getFirstStartAt(), closeHours, schedule.getCapacity(),
                        remaining, now);
                if (view.status() == Status.OPEN) {
                    open.add(schedule.getId());
                }
            }
        }

        assertThat(open).hasSizeBetween(1, total - 1);
        assertThat(query.findBookableScheduleIds(now)).containsExactlyInAnyOrderElementsOf(open);
    }

    /** 마감 앞뒤와 시작 앞뒤의 일정과, 자리가 남거나 찼거나 다시 빈 일정 */
    private List<ProgramSchedule> schedulesAround(long programId, Duration close) {
        List<ProgramSchedule> made = new ArrayList<>();
        for (Duration gap : List.of(Duration.ofNanos(1000), Duration.ofSeconds(1), Duration.ofMinutes(1), HOUR, DAY)) {
            made.add(newSchedule(programId, close.plus(gap)));
            if (close.compareTo(gap) > 0) {
                made.add(newSchedule(programId, close.minus(gap)));
            }
        }
        if (close.isPositive()) {
            made.add(newSchedule(programId, close));
        }
        ProgramSchedule partly = newSchedule(programId, close.plus(DAY));
        requestedBooking(GUEST, partly, 9);
        ProgramSchedule full = newSchedule(programId, close.plus(DAY));
        requestedBooking(GUEST, full, 4);
        confirmedBooking("b@example.com", full, 6);
        ProgramSchedule freed = newSchedule(programId, close.plus(DAY));
        setBookingStatus(confirmedBooking(GUEST, freed, 10), "CANCELLED_BY_GUEST");
        made.addAll(List.of(partly, full, freed));
        return made;
    }
}
