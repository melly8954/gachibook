package com.gachibook.notification.announcement;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ScheduleAnnouncementRepository extends JpaRepository<ScheduleAnnouncement, Long> {

    /** 일정에 보낸 안내의 수 */
    record SentCount(long scheduleId, long count) {
    }

    /** 최신순 */
    List<ScheduleAnnouncement> findByScheduleIdOrderByIdDesc(long scheduleId);

    long countByScheduleId(long scheduleId);

    long countByScheduleIdAndCreatedAtGreaterThanEqual(long scheduleId, Instant from);

    @Query("""
            select new com.gachibook.notification.announcement.ScheduleAnnouncementRepository$SentCount(a.scheduleId,
                       count(a))
              from ScheduleAnnouncement a where a.scheduleId in :scheduleIds group by a.scheduleId""")
    List<SentCount> findSentCounts(Collection<Long> scheduleIds);

    /** 일정마다 보낸 안내의 수. 보낸 적이 없는 일정은 결과에 없다 */
    default Map<Long, Long> countBySchedule(Collection<Long> scheduleIds) {
        return findSentCounts(scheduleIds).stream()
                .collect(Collectors.toMap(SentCount::scheduleId, SentCount::count));
    }

    /** 회원의 개인정보를 지울 때 바꿀 안내를 번호 순서로 한꺼번에 잠금. 손님과 호스트를 동시에 지워도 서로 기다리지 않는다 */
    @Query(value = """
            select id from schedule_announcement
             where host_member_id = :memberId
                or schedule_id in (select schedule_id from booking where member_id = :memberId)
             order by id for update""", nativeQuery = true)
    List<Long> lockRelatedTo(long memberId);

    @Modifying
    @Query(value = "delete from schedule_announcement where host_member_id = :memberId", nativeQuery = true)
    void deleteByHostMemberId(long memberId);

    /** 그 회원이 예약한 적이 있는 일정의 안내 글을 비우기 */
    @Modifying
    @Query(value = """
            update schedule_announcement set content = null
             where content is not null
               and schedule_id in (select schedule_id from booking where member_id = :memberId)""", nativeQuery = true)
    void eraseContentsSeenBy(long memberId);
}
