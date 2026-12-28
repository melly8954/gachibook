package com.gachibook.notification.core;

import com.gachibook.audit.purge.PurgedItem;
import com.gachibook.notification.announcement.ScheduleAnnouncementRepository;
import com.gachibook.notification.inbox.NotificationSettingRepository;
import java.util.EnumSet;
import java.util.Set;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 회원의 개인정보를 지울 때의 알림과 일정 안내 처리 (004 FR-004, 009 data-model 7장) */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class NotificationMemberCleanup {

    private final NotificationRepository notifications;
    private final NotificationSettingRepository settings;
    private final ScheduleAnnouncementRepository announcements;

    public NotificationMemberCleanup(NotificationRepository notifications, NotificationSettingRepository settings,
            ScheduleAnnouncementRepository announcements) {
        this.notifications = notifications;
        this.settings = settings;
        this.announcements = announcements;
    }

    /**
     * 그 회원의 알림, 설정, 보낸 안내를 지우고, 그 회원에 관한 글이 있을 수 있는 다른 회원의 알림과 안내에서 글을 비우기
     *
     * <p>안내에 그 손님의 이름이 있을 수 있어, 예약한 적이 있는 일정의 안내는 다른 손님이 받은 것도 비운다(009 research R12).
     * 예약의 사유 글을 비운 뒤에 부른다. 덧붙인 글에는 사유처럼 사람이 쓴 글이 있다.
     *
     * @return 실제로 지운 항목. 파기 기록에 적는다 (012 FR-004)
     */
    public Set<PurgedItem> deleteAll(long memberId) {
        // 잠그는 순서는 schedule_announcement → notification (009 data-model 7장)
        announcements.lockRelatedTo(memberId);
        int announced = announcements.deleteByHostMemberId(memberId) + announcements.eraseContentsSeenBy(memberId);
        notifications.lockRelatedTo(memberId);
        int notified = notifications.deleteByMemberId(memberId) + notifications.eraseDetailsRelatedTo(memberId);
        // 안내의 글을 그대로 옮긴 알림이라 안내로 침
        announced += notifications.eraseAnnouncementsSeenBy(memberId);
        notified += settings.deleteByMemberId(memberId);
        Set<PurgedItem> purged = EnumSet.noneOf(PurgedItem.class);
        if (notified > 0) {
            purged.add(PurgedItem.NOTIFICATIONS);
        }
        if (announced > 0) {
            purged.add(PurgedItem.ANNOUNCEMENTS);
        }
        return purged;
    }
}
