package com.gachibook.booking.core;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    /** 일정의 자리를 차지한 인원 */
    record TakenSeats(long scheduleId, long people) {
    }

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Booking b where b.id = :id")
    Optional<Booking> findForUpdate(long id);

    /** 상태가 바뀌지 않게만 하는 잠금 */
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select b from Booking b where b.id = :id")
    Optional<Booking> findForShare(long id);

    /** 다른 요청이 잠근 예약은 기다리지 않고 비어 있는 것으로 답하는 잠금 */
    @Query(value = "select id from booking where id = :id for update skip locked", nativeQuery = true)
    Optional<Long> lockUnlessLocked(long id);

    boolean existsByIdAndMemberId(long id, long memberId);

    Optional<Booking> findByIdAndMemberId(long id, long memberId);

    /** 그 호스트의 프로그램에 들어온 예약이면 프로그램의 번호. 삭제 표시된 프로그램도 찾는다 */
    @Query("""
            select p.id from Booking b
              join ProgramSchedule s on s.id = b.scheduleId
              join Program p on p.id = s.programId
             where b.id = :id and p.hostMemberId = :hostMemberId""")
    Optional<Long> findHostedProgramId(long id, long hostMemberId);

    @Query("""
            select b.id from Booking b
             where b.memberId = :memberId and b.scheduleId = :scheduleId and b.status in (REQUESTED, CONFIRMED)""")
    Optional<Long> findActiveId(long memberId, long scheduleId);

    @Query("""
            select new com.gachibook.booking.core.BookingRepository$TakenSeats(b.scheduleId, sum(b.people))
              from Booking b
             where b.scheduleId in :scheduleIds and b.status in (REQUESTED, CONFIRMED)
             group by b.scheduleId""")
    List<TakenSeats> sumActivePeople(Collection<Long> scheduleIds);

    /** 예약이 없는 일정은 결과에 없다 */
    @Query("""
            select new com.gachibook.booking.core.ScheduleBookings(b.scheduleId,
                       sum(case when b.status in (REQUESTED, CONFIRMED) then b.people else 0 end),
                       sum(case when b.status = REQUESTED then 1 else 0 end),
                       sum(case when b.status in (REQUESTED, CONFIRMED) then 1 else 0 end),
                       count(b))
              from Booking b
             where b.scheduleId in :scheduleIds
             group by b.scheduleId""")
    List<ScheduleBookings> countBySchedule(Collection<Long> scheduleIds);

    @Query("""
            select b.id from Booking b
             where b.scheduleId = :scheduleId and b.status in (REQUESTED, CONFIRMED) order by b.id""")
    List<Long> findActiveIdsByScheduleId(long scheduleId);

    @Query("""
            select count(b) > 0 from Booking b join ProgramSchedule s on s.id = b.scheduleId
             where s.programId = :programId and b.status in (REQUESTED, CONFIRMED)""")
    boolean existsActiveInProgram(long programId);

    @Query("select count(b) > 0 from Booking b where b.memberId = :memberId and b.status in (REQUESTED, CONFIRMED)")
    boolean existsActiveByMemberId(long memberId);

    @Query("""
            select count(b) > 0 from Booking b
              join ProgramSchedule s on s.id = b.scheduleId
              join Program p on p.id = s.programId
             where p.hostMemberId = :hostMemberId and b.status in (REQUESTED, CONFIRMED)""")
    boolean existsActiveByHostMemberId(long hostMemberId);

    /** 끝난 예약만 있는 프로그램도 포함한다 */
    @Query("""
            select distinct p.id from Booking b
              join ProgramSchedule s on s.id = b.scheduleId
              join Program p on p.id = s.programId
             where p.hostMemberId = :hostMemberId""")
    List<Long> findBookedProgramIds(long hostMemberId);

    /** 자동 거절 기한이 지난 신청됨 */
    @Query("select b.id from Booking b where b.status = REQUESTED and b.rejectDueAt <= :now order by b.id")
    List<Long> findExpiredIds(Instant now);

    /** 마지막 회차가 시작된 확정됨 */
    @Query("""
            select b.id from Booking b join ProgramSchedule s on s.id = b.scheduleId
             where b.status = CONFIRMED and s.lastStartAt <= :now order by b.id""")
    List<Long> findCompletableIds(Instant now);

    @Query(value = "select nextval('booking_number_seq')", nativeQuery = true)
    long nextNumber();
}
