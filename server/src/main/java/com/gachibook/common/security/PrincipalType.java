package com.gachibook.common.security;

/** 로그인 주체의 종류. 회원 ID와 운영자 ID는 따로 매겨지므로 ID는 늘 종류와 함께 쓴다 (001 research R5) */
public enum PrincipalType {
    MEMBER,
    OPERATOR
}
