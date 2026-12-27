package com.gachibook.notification.device;

import io.swagger.v3.oas.annotations.media.Schema;

/** 브라우저의 구독. 값은 {@link NotificationDeviceService}가 확인한다 */
public record BrowserSubscriptionForm(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "PushSubscription의 endpoint") String endpoint,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "PushSubscription의 keys.p256dh") String p256dh,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "PushSubscription의 keys.auth") String auth) {

    // 구독 주소와 키가 로그에 남지 않게 함
    @Override
    public String toString() {
        return "BrowserSubscriptionForm[가림]";
    }
}
