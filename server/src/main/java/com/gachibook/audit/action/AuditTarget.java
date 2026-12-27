package com.gachibook.audit.action;

/**
 * 작업 기록의 대상
 *
 * @param id 순서 바꾸기처럼 하나가 아니면 null
 * @param name 기록할 때의 이름. 회원의 이름은 남기지 않으므로 호스트이면 null (012 research R5)
 * @param memberId 사유와 전후 값에 정보가 있을 수 있는 회원. 없으면 null
 */
public record AuditTarget(Long id, String name, Long memberId) {

    public static AuditTarget host(long memberId) {
        return new AuditTarget(memberId, null, memberId);
    }

    public static AuditTarget program(long id, String title, long hostMemberId) {
        return new AuditTarget(id, title, hostMemberId);
    }

    public static AuditTarget of(long id, String name) {
        return new AuditTarget(id, name, null);
    }

    /** 점검한 달 */
    public static AuditTarget month(String name) {
        return new AuditTarget(null, name, null);
    }

    /** 순서 바꾸기의 대상 */
    public static AuditTarget all() {
        return new AuditTarget(null, "전체", null);
    }
}
