package com.gachibook.member.account;

/** 회원 상태 (004 data-model 1장) */
public enum MemberStatus {

    ACTIVE,
    /** 탈퇴 유예. 7일 안에 철회할 수 있다 */
    WITHDRAWING,
    /** 개인정보를 지운 회원. 회원 번호만 남는다 */
    DELETED
}
