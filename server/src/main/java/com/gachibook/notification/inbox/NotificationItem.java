package com.gachibook.notification.inbox;

import com.gachibook.notification.core.Notification;
import com.gachibook.notification.core.NotificationKind;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/** 알림함의 행 (009 C-16, H-11, notification-api 1장) */
public record NotificationItem(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) NotificationKind kind,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String message,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                description = "사유, 장소, 처리 기한처럼 덧붙이는 글") String detail,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "누르면 여는 웹의 경로") String targetPath,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean read,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant createdAt) {

    static NotificationItem of(Notification notification) {
        return new NotificationItem(notification.getId(), notification.getKind(), notification.getMessage(),
                notification.getDetail(), notification.getTargetPath(), notification.isRead(),
                notification.getCreatedAt());
    }
}
