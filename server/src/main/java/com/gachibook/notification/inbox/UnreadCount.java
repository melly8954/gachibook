package com.gachibook.notification.inbox;

import io.swagger.v3.oas.annotations.media.Schema;

/** 안 읽은 알림 수 (009 notification-api 1장) */
public record UnreadCount(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long count) {
}
