package com.gachibook.notification.core;

/** 알림의 종류 (009 data-model 2장) */
public enum NotificationKind {

    BOOKING_CONFIRMED(Inbox.CUSTOMER, "예약 확정"),
    BOOKING_REJECTED(Inbox.CUSTOMER, "예약 거절"),
    BOOKING_EXPIRED(Inbox.CUSTOMER, "예약 거절"),
    BOOKING_CANCELLED_BY_HOST(Inbox.CUSTOMER, "예약 취소"),
    SCHEDULE_CANCELLED(Inbox.CUSTOMER, "일정 취소"),
    SESSION_REMINDER(Inbox.CUSTOMER, "내일 일정 안내"),
    SCHEDULE_ANNOUNCEMENT(Inbox.CUSTOMER, "호스트 안내"),
    NO_SHOW_MARKED(Inbox.CUSTOMER, "불참 표시"),
    NO_SHOW_WITHDRAWN(Inbox.CUSTOMER, "불참 표시 철회"),
    HOST_APPLICATION_APPROVED(Inbox.CUSTOMER, "입점 승인"),
    HOST_APPLICATION_REJECTED(Inbox.CUSTOMER, "입점 반려"),
    NOTICE(Inbox.CUSTOMER, "공지사항"),

    BOOKING_REQUESTED(Inbox.HOST, "새 예약 신청"),
    BOOKING_AUTO_CONFIRMED(Inbox.HOST, "새 예약"),
    BOOKING_CANCELLED_BY_GUEST(Inbox.HOST, "예약 취소"),
    BOOKING_PEOPLE_REDUCED(Inbox.HOST, "예약 인원 변경"),
    BOOKING_DUE_SOON(Inbox.HOST, "처리 기한 임박"),
    NAME_CHANGE_APPROVED(Inbox.HOST, "활동명 변경 승인"),
    NAME_CHANGE_REJECTED(Inbox.HOST, "활동명 변경 반려"),
    HOST_SUSPENDED(Inbox.HOST, "활동 정지"),
    HOST_RELEASED(Inbox.HOST, "활동 정지 해제"),
    PROGRAM_HIDDEN(Inbox.HOST, "프로그램 비공개"),
    PROGRAM_HIDING_RELEASED(Inbox.HOST, "프로그램 비공개 해제"),
    HOST_NOTICE(Inbox.HOST, "공지사항");

    private final Inbox inbox;
    private final String pushTitle;

    NotificationKind(Inbox inbox, String pushTitle) {
        this.inbox = inbox;
        this.pushTitle = pushTitle;
    }

    public Inbox getInbox() {
        return inbox;
    }

    public String getPushTitle() {
        return pushTitle;
    }

    /** 회원이 푸시를 끌 수 있는 종류인지 여부 (009 FR-005) */
    public boolean isPushOptional() {
        return this == SESSION_REMINDER || this == BOOKING_DUE_SOON;
    }
}
