package com.gachibook.audit.access;

/** 접근 기록의 종류 (012 data-model 2장) */
public enum AccessKind {
    DETAIL,
    /** 호스트의 예약자 목록 */
    LIST,
    SEARCH,
    EXPORT,
    LOGIN_SUCCESS,
    LOGIN_FAILURE
}
