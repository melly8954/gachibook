package com.gachibook.booking.core;

/** 정해진 사유. EXPIRED는 자동 거절에만, 나머지는 손님 취소에만 쓴다 (008 research R9) */
public enum BookingReason {
    SCHEDULE_CHANGE, PERSONAL, OTHER_PROGRAM, OTHER, EXPIRED
}
