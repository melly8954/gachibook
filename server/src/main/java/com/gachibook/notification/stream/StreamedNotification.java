package com.gachibook.notification.stream;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.gachibook.notification.inbox.NotificationItem;

/**
 * 화면에 바로 보내는 새 알림 (009 notification-api 2장). 알림함의 행에 안 읽은 수를 더한 모양이다
 *
 * @param count 그 알림함의 안 읽은 수
 */
record StreamedNotification(@JsonUnwrapped NotificationItem item, long count) {
}
