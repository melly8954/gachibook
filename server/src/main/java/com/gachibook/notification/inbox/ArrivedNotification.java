package com.gachibook.notification.inbox;

import com.gachibook.notification.core.Inbox;

/** 방금 온 알림과 그 알림함의 안 읽은 수 (009 FR-006) */
public record ArrivedNotification(Inbox inbox, NotificationItem item, long unreadCount) {
}
