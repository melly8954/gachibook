package com.gachibook.notification.core;

import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

/**
 * 알림의 조회와 변경. {@code expiredUntil}까지 만든 알림은 없는 것으로 다룬다 (009 FR-004)
 *
 * <p>여러 건을 바꾸는 문장은 서로 기다리지 않게 번호 순서로 잠근다(009 research R11).
 */
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    /**
     * @param before 이 번호보다 앞의 알림만
     * @param unreadOnly 안 읽은 알림만
     */
    @Query("""
            select n from Notification n
             where n.memberId = :memberId and n.inbox = :inbox and n.createdAt > :expiredUntil and n.id < :before
               and (:unreadOnly = false or n.readAt is null)
             order by n.id desc""")
    List<Notification> findBefore(long memberId, Inbox inbox, Instant expiredUntil, long before, boolean unreadOnly,
            Limit limit);

    @Query("""
            select n from Notification n
             where n.memberId = :memberId and n.inbox = :inbox and n.createdAt > :expiredUntil
             order by n.id desc""")
    Page<Notification> findPage(long memberId, Inbox inbox, Instant expiredUntil, Pageable page);

    @Query("""
            select count(n) from Notification n
             where n.memberId = :memberId and n.inbox = :inbox and n.createdAt > :expiredUntil""")
    long count(long memberId, Inbox inbox, Instant expiredUntil);

    @Query("""
            select count(n) from Notification n
             where n.memberId = :memberId and n.inbox = :inbox and n.createdAt > :expiredUntil and n.readAt is null""")
    long countUnread(long memberId, Inbox inbox, Instant expiredUntil);

    /** 읽음으로 바꾸기. 처음 읽은 시각은 그대로 둔다. 자기 알림함에 없으면 0 */
    @Modifying
    @Query("""
            update Notification n set n.readAt = coalesce(n.readAt, :now)
             where n.id = :id and n.memberId = :memberId and n.inbox = :inbox and n.createdAt > :expiredUntil""")
    int markRead(long id, long memberId, Inbox inbox, Instant expiredUntil, Instant now);

    /** {@code lastId}까지의 안 읽은 알림을 읽음으로 바꾸기 */
    @Modifying
    @Query(value = """
            with unread as materialized (
                select id from notification
                 where member_id = :memberId and inbox = :#{#inbox.name()} and read_at is null and id <= :lastId
                 order by id for update)
            update notification n set read_at = :now from unread where n.id = unread.id""", nativeQuery = true)
    void markAllRead(long memberId, Inbox inbox, long lastId, Instant now);

    /**
     * 회원의 개인정보를 지울 때 바꿀 알림을 번호 순서로 한꺼번에 잠금
     *
     * <p>그 회원의 알림, 그 회원이 하거나 받은 예약에 관한 다른 회원의 알림, 그 회원이 예약한 적이 있는 일정의 안내로 만든 알림이다.
     * 나눠 잠그면 손님과 호스트를 동시에 지울 때 서로 기다린다.
     */
    @Query(value = """
            select id from notification
             where id in (
                   select id from notification where member_id = :memberId
                   union
                   select n.id from notification n
                     join booking b on b.id = n.booking_id
                     join program_schedule s on s.id = b.schedule_id
                     join program p on p.id = s.program_id
                    where b.member_id = :memberId or p.host_member_id = :memberId
                   union
                   select n.id from notification n
                     join schedule_announcement a on a.id = n.announcement_id
                    where a.schedule_id in (select schedule_id from booking where member_id = :memberId))
             order by id for update""", nativeQuery = true)
    List<Long> lockRelatedTo(long memberId);

    @Modifying
    @Query(value = "delete from notification where member_id = :memberId", nativeQuery = true)
    int deleteByMemberId(long memberId);

    /** 그 회원이 하거나 받은 예약에 관한 알림의 덧붙인 글을 비우기 */
    @Modifying
    @Query(value = """
            update notification n set detail = null
              from booking b
              join program_schedule s on s.id = b.schedule_id
              join program p on p.id = s.program_id
             where n.booking_id = b.id and n.detail is not null
               and (b.member_id = :memberId or p.host_member_id = :memberId)""", nativeQuery = true)
    int eraseDetailsRelatedTo(long memberId);

    /** 그 회원이 예약한 적이 있는 일정의 안내로 만든 알림의 글을 비우기. 호스트가 보낸 안내는 예약으로 찾아 이미 비웠다 */
    @Modifying
    @Query(value = """
            update notification n set detail = null
              from schedule_announcement a
             where n.announcement_id = a.id and n.detail is not null
               and a.schedule_id in (select schedule_id from booking where member_id = :memberId)""",
            nativeQuery = true)
    int eraseAnnouncementsSeenBy(long memberId);

    /** 보관 기간이 지난 알림을 {@code size}건까지 지우고 지운 수를 돌려줌. 다른 요청이 잠근 알림은 건너뛴다 */
    @Modifying
    @Query(value = """
            delete from notification where id in (
                select id from notification where created_at <= :expiredUntil
                 order by id limit :size for update skip locked)""", nativeQuery = true)
    int deleteExpired(Instant expiredUntil, int size);
}
