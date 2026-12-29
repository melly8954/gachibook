package com.gachibook.notification.inbox;

import com.gachibook.common.paging.CursorResponse;
import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.notification.core.Inbox;
import com.gachibook.notification.core.Notification;
import com.gachibook.notification.core.NotificationRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 회원의 알림함 (009 FR-004). 남의 알림, 다른 알림함의 알림, 90일이 지난 알림은 없는 것과 같다 (001 FR-016) */
@Service
@Transactional
public class NotificationInbox {

    private static final int PAGE_SIZE = 10;

    private final NotificationRepository notifications;
    private final Clock clock;

    public NotificationInbox(NotificationRepository notifications, Clock clock) {
        this.notifications = notifications;
        this.clock = clock;
    }

    /**
     * 손님 알림함의 한 쪽. 전체 수는 첫 쪽에만 담는다
     *
     * @param encodedCursor 첫 쪽이면 null
     * @param unreadOnly 안 읽은 알림만. 전체 수도 안 읽은 수가 된다
     */
    @Transactional(readOnly = true)
    public CursorResponse<NotificationItem> findForGuest(long memberId, String encodedCursor, boolean unreadOnly) {
        long before = encodedCursor == null ? Long.MAX_VALUE : NotificationCursor.decode(encodedCursor).id();
        Instant expiredUntil = expiredUntil();
        // 하나 더 읽어 다음 쪽이 있는지 확인
        List<Notification> rows = notifications.findBefore(memberId, Inbox.CUSTOMER, expiredUntil, before,
                unreadOnly, Limit.of(PAGE_SIZE + 1));
        List<NotificationItem> items = rows.stream().limit(PAGE_SIZE).map(NotificationItem::of).toList();
        String next = rows.size() > PAGE_SIZE ? new NotificationCursor(items.getLast().id()).encode() : null;
        if (encodedCursor != null) {
            return CursorResponse.next(items, next);
        }
        long total = unreadOnly ? notifications.countUnread(memberId, Inbox.CUSTOMER, expiredUntil)
                : notifications.count(memberId, Inbox.CUSTOMER, expiredUntil);
        return CursorResponse.first(items, next, total);
    }

    /** 호스트 센터 알림함의 한 쪽 */
    @Transactional(readOnly = true)
    public PageResponse<NotificationItem> findForHost(long memberId, PageQuery page) {
        return PageResponse.from(notifications.findPage(memberId, Inbox.HOST, expiredUntil(),
                page.toPageable(Set.of(), Sort.unsorted())).map(NotificationItem::of));
    }

    /** 안 읽은 수 */
    @Transactional(readOnly = true)
    public long countUnread(long memberId, Inbox inbox) {
        return notifications.countUnread(memberId, inbox, expiredUntil());
    }

    /** 화면에 바로 보낼 새 알림. 그 사이 지워졌으면 비어 있다 */
    @Transactional(readOnly = true)
    public Optional<ArrivedNotification> findArrived(long id) {
        return notifications.findById(id).map(saved -> new ArrivedNotification(saved.getInbox(),
                NotificationItem.of(saved), countUnread(saved.getMemberId(), saved.getInbox())));
    }

    /** 읽음으로 바꾸고 남은 안 읽은 수를 돌려줌. 이미 읽었어도 같다 */
    public long read(long memberId, Inbox inbox, long id) {
        Instant now = clock.instant();
        if (notifications.markRead(id, memberId, inbox, Notification.expiredUntil(now), now) == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        return countUnread(memberId, inbox);
    }

    /** 화면이 받은 가장 최근 알림까지 읽음으로 바꾸고 남은 안 읽은 수를 돌려줌. 그 뒤에 온 알림은 그대로 둔다 */
    public long readAll(long memberId, Inbox inbox, long lastId) {
        notifications.markAllRead(memberId, inbox, lastId, clock.instant());
        return countUnread(memberId, inbox);
    }

    private Instant expiredUntil() {
        return Notification.expiredUntil(clock.instant());
    }
}
