package com.gachibook.notification.inbox;

import com.gachibook.notification.core.NotificationKind;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;

/** 회원이 끈 푸시 (009 FR-005, data-model 5장). 행이 없으면 모두 켜진 것이다. 저장은 저장소의 SQL이 한다 */
@Entity
public class NotificationSetting {

    @Id
    private Long memberId;

    @Column(nullable = false)
    private boolean sessionReminderPush;

    @Column(nullable = false)
    private boolean dueSoonPush;

    protected NotificationSetting() {
    }

    /** 그 종류의 푸시를 켰는지 여부. 끌 수 없는 종류는 늘 켜져 있다 */
    public boolean isPushOn(NotificationKind kind) {
        return switch (kind) {
            case SESSION_REMINDER -> sessionReminderPush;
            case BOOKING_DUE_SOON -> dueSoonPush;
            default -> true;
        };
    }
}
