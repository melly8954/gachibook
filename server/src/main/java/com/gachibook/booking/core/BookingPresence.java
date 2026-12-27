package com.gachibook.booking.core;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 프로그램, 일정, 회원에 예약이 있는지의 조회 (008 integration 2장)
 *
 * <p>거절할지 정할 때는 신청이 잠그는 행(회원이나 프로그램)을 배타 잠금한 뒤에 부른다. 그래야 확인한 뒤에 새 예약이 생기지
 * 않는다.
 */
@Component
@Transactional(readOnly = true)
public class BookingPresence {

    private final BookingRepository bookings;

    public BookingPresence(BookingRepository bookings) {
        this.bookings = bookings;
    }

    /** 일정마다 예약의 수. 예약이 없는 일정도 결과에 있다 */
    public Map<Long, ScheduleBookings> countBySchedule(Collection<Long> scheduleIds) {
        Map<Long, ScheduleBookings> found = bookings.countBySchedule(scheduleIds).stream()
                .collect(Collectors.toMap(ScheduleBookings::scheduleId, Function.identity()));
        return scheduleIds.stream()
                .collect(Collectors.toMap(Function.identity(),
                        id -> found.getOrDefault(id, ScheduleBookings.none(id))));
    }

    public ScheduleBookings countOf(long scheduleId) {
        return countBySchedule(List.of(scheduleId)).get(scheduleId);
    }

    public boolean hasActiveInProgram(long programId) {
        return bookings.existsActiveInProgram(programId);
    }

    /** 그 회원이 손님으로 한 활성 예약이 있는지 여부 */
    public boolean hasActiveAsGuest(long memberId) {
        return bookings.existsActiveByMemberId(memberId);
    }

    /** 그 회원이 호스트로 받은 활성 예약이 있는지 여부 */
    public boolean hasActiveAsHost(long memberId) {
        return bookings.existsActiveByHostMemberId(memberId);
    }

    /** 예약을 하나라도 받은 적이 있는 프로그램 */
    public Set<Long> findBookedPrograms(long hostMemberId) {
        return Set.copyOf(bookings.findBookedProgramIds(hostMemberId));
    }
}
