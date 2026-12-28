package com.gachibook.audit.purge;

/** 개인정보를 지울 때 파기 기록에 적는 항목. 적는 순서대로 둔다 (012 data-model 3장) */
public enum PurgedItem {
    NAME("이름"),
    EMAIL("이메일"),
    PHONE("연락처"),
    PASSWORD("비밀번호"),
    SESSIONS("로그인 기록과 알림 기기"),
    CONSENTS("약관 동의 기록"),
    HOST_PROFILE("호스트 프로필"),
    HOST_REVIEWS("입점·활동명 심사"),
    HOST_SUSPENSIONS("활동 정지 이력"),
    PROGRAMS("프로그램"),
    BOOKING_REASONS("예약의 사유 글"),
    NOTIFICATIONS("알림과 알림 설정"),
    ANNOUNCEMENTS("일정 안내"),
    AUDIT_TEXTS("작업 기록의 사유와 전후 값");

    private final String label;

    PurgedItem(String label) {
        this.label = label;
    }

    /** 기록에 적는 이름 */
    public String label() {
        return label;
    }
}
