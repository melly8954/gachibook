package com.gachibook.notification.core;

/** 알림을 저장함. 사건의 트랜잭션 안에서 나오므로, 바깥으로 보내는 일은 커밋된 뒤에 한다 (009 research R1) */
public record NotificationSaved(long notificationId, long memberId) {
}
