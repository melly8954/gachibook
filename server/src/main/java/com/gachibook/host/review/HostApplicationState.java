package com.gachibook.host.review;

/** 회원의 입점 상태 (005 research R2) */
public enum HostApplicationState {

    NONE,
    PENDING,
    REJECTED,
    APPROVED,
    SUSPENDED,
    /** 그만둠 */
    RESIGNED;

    boolean canApply() {
        return this == NONE || this == REJECTED || this == RESIGNED;
    }
}
