package com.gachibook.notice;

/** 저장하는 공지의 상태. 게시 예약은 PUBLISHED이고 게시 시각이 아직 되지 않은 것이다 (010 research R3) */
public enum NoticeStatus {
    DRAFT,
    PUBLISHED,
    HIDDEN
}
