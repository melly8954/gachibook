package com.gachibook.operator.auth;

/** 로그인에서 지금 할 일. 저장하지 않고 계정과 로그인 기록에서 계산한다 (002 research R2) */
public enum LoginStage {
    OTP_REQUIRED,
    PASSWORD_CHANGE_REQUIRED,
    OTP_ENROLLMENT_REQUIRED,
    /** 로그인을 마침. 이 단계에서만 관리자 API를 쓸 수 있다 */
    ACTIVE
}
