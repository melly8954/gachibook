package com.gachibook.notice;

import java.time.Instant;

/** 운영자에게 보이는 공지의 상태. 저장하지 않고 조회할 때의 시각으로 정한다 (010 research R3) */
public enum NoticeDisplayStatus {

    DRAFT,
    SCHEDULED,
    PUBLISHED,
    HIDDEN;

    /** @param publishAt 작성 중이면 null */
    static NoticeDisplayStatus of(NoticeStatus status, Instant publishAt, Instant now) {
        return switch (status) {
            case DRAFT -> DRAFT;
            case PUBLISHED -> publishAt.isAfter(now) ? SCHEDULED : PUBLISHED;
            case HIDDEN -> HIDDEN;
        };
    }
}
