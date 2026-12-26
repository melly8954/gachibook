package com.gachibook.booking.core;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface BookingHistoryRepository extends JpaRepository<BookingHistory, Long> {

    /** 그 종류의 마지막 이력. 같은 예약의 이력은 ID 순서다 */
    Optional<BookingHistory> findFirstByBookingIdAndKindOrderByIdDesc(long bookingId, BookingHistory.Kind kind);

    /** 그 회원이 하거나 받은 예약에서 글이 있는 이력을 번호 순서로 잠금 */
    @Query(value = """
            select h.id from booking_history h
             where h.reason_text is not null
               and h.booking_id in (
                   select b.id from booking b
                     join program_schedule s on s.id = b.schedule_id
                     join program p on p.id = s.program_id
                    where b.member_id = :memberId or p.host_member_id = :memberId)
             order by h.id for update of h""", nativeQuery = true)
    List<Long> lockReasonsOf(long memberId);

    @Modifying
    @Query("update BookingHistory h set h.reasonText = null where h.id in :ids")
    void eraseReasons(Collection<Long> ids);
}
