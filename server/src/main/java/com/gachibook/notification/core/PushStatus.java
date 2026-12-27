package com.gachibook.notification.core;

/** 알림의 푸시 상태 (009 data-model 1장) */
public enum PushStatus {

    /** 회원이 끈 알림 */
    NONE,
    /** 커밋되면 보낼 알림 */
    WAITING,
    /** 기기마다 발송 행을 만든 알림 */
    QUEUED
}
