package com.gachibook.booking.core;

import com.gachibook.booking.core.BookingRepository.TakenSeats;
import com.gachibook.program.schedule.ProgramSchedule;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 활성 예약이 차지한 자리. 따로 저장하지 않고 늘 예약에서 더한다 (008 FR-002, research R1) */
@Component
@Transactional(readOnly = true)
public class BookingSeats {

    private final BookingRepository bookings;

    public BookingSeats(BookingRepository bookings) {
        this.bookings = bookings;
    }

    /** 일정마다 차지한 인원. 활성 예약이 없는 일정은 결과에 없다 */
    public Map<Long, Integer> getTaken(Collection<Long> scheduleIds) {
        return bookings.sumActivePeople(scheduleIds).stream()
                .collect(Collectors.toMap(TakenSeats::scheduleId, taken -> Math.toIntExact(taken.people())));
    }

    /** 일정 하나의 잔여석. 신청과 정원 변경은 일정을 잠근 뒤에 부른다 */
    public int getRemaining(ProgramSchedule schedule) {
        long id = schedule.getId();
        return schedule.getCapacity() - getTaken(List.of(id)).getOrDefault(id, 0);
    }
}
