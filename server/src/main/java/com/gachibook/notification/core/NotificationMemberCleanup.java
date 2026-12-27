package com.gachibook.notification.core;

import com.gachibook.notification.inbox.NotificationSettingRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 회원의 개인정보를 지울 때의 알림 처리 (004 FR-004, 009 data-model 7장) */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class NotificationMemberCleanup {

    private final NotificationRepository notifications;
    private final NotificationSettingRepository settings;

    public NotificationMemberCleanup(NotificationRepository notifications, NotificationSettingRepository settings) {
        this.notifications = notifications;
        this.settings = settings;
    }

    /**
     * 그 회원의 알림과 설정을 지우고, 그 회원이 하거나 받은 예약에 관한 다른 회원의 알림에서 덧붙인 글을 비우기
     *
     * <p>예약의 사유 글을 비운 뒤에 부른다. 덧붙인 글에는 사유처럼 사람이 쓴 글이 있다.
     */
    public void deleteAll(long memberId) {
        notifications.lockRelatedTo(memberId);
        notifications.deleteByMemberId(memberId);
        notifications.eraseDetailsRelatedTo(memberId);
        settings.deleteByMemberId(memberId);
    }
}
