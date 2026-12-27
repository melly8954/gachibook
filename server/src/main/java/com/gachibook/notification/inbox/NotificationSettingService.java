package com.gachibook.notification.inbox;

import com.gachibook.notification.core.NotificationKind;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 푸시 설정의 조회와 변경 (009 FR-005) */
@Service
@Transactional
public class NotificationSettingService {

    private final NotificationSettingRepository settings;

    public NotificationSettingService(NotificationSettingRepository settings) {
        this.settings = settings;
    }

    /** 그 종류의 푸시를 켰는지 여부. 정한 적이 없으면 켜진 것이다 */
    @Transactional(readOnly = true)
    public boolean isPushOn(long memberId, NotificationKind kind) {
        return settings.findById(memberId).map(setting -> setting.isPushOn(kind)).orElse(true);
    }

    /** 회차 전날 안내의 푸시를 켜거나 끄기 */
    public void changeSessionReminderPush(long memberId, boolean on) {
        settings.saveSessionReminderPush(memberId, on);
    }

    /** 처리 기한 임박의 푸시를 켜거나 끄기 */
    public void changeDueSoonPush(long memberId, boolean on) {
        settings.saveDueSoonPush(memberId, on);
    }
}
