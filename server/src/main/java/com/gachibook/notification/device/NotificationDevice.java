package com.gachibook.notification.device;

import java.util.UUID;

/**
 * 알림 받을 기기 (009 data-model 3장)
 *
 * @param address 푸시 토큰 또는 브라우저의 구독 주소
 * @param p256dh 브라우저 구독의 암호화 키. 앱이면 {@code auth}와 함께 null
 */
public record NotificationDevice(long id, UUID sessionId, DeviceChannel channel, String address, String p256dh,
        String auth) {

    // 토큰과 구독 주소가 로그에 남지 않게 함 (009 research R6)
    @Override
    public String toString() {
        return "NotificationDevice[id=" + id + ", channel=" + channel + "]";
    }
}
