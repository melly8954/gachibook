package com.gachibook.notification.device;

import com.gachibook.notification.core.Inbox;

/** 푸시를 받는 곳 (009 data-model 3장) */
public enum DeviceChannel {

    APP,
    CUSTOMER_WEB,
    HOST_WEB;

    /** 그 알림함의 알림을 받는지 여부. 앱에는 호스트의 새 신청도 가야 하므로 두 알림함을 모두 받는다 */
    public boolean receives(Inbox inbox) {
        return switch (this) {
            case APP -> true;
            case CUSTOMER_WEB -> inbox == Inbox.CUSTOMER;
            case HOST_WEB -> inbox == Inbox.HOST;
        };
    }
}
