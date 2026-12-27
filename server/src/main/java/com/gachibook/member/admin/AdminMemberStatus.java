package com.gachibook.member.admin;

import com.gachibook.member.account.MemberStatus;

/** 운영자에게 보이는 회원의 상태. 개인정보를 지운 회원은 조회되지 않으므로 값도 없다 (011 research R5) */
public enum AdminMemberStatus {
    ACTIVE,
    /** 탈퇴 유예 */
    WITHDRAWING;

    static AdminMemberStatus of(MemberStatus status) {
        return valueOf(status.name());
    }

    MemberStatus toStored() {
        return MemberStatus.valueOf(name());
    }
}
