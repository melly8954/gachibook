package com.gachibook.host.resignation;

/** 호스트를 그만둘 수 없는 이유 (005 host-api 5장) */
public enum ResignBlockReason {
    /** 활동 정지 중 */
    SUSPENDED,
    /** 공개한 프로그램이 있음 */
    PUBLIC_PROGRAM,
    /** 활성 예약을 받은 일정이 있음 */
    HOST_ACTIVE_BOOKING
}
