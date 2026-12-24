package com.gachibook.common.security;

import java.util.Set;

/** 로그인 주체. 역할은 요청마다 DB에서 다시 읽은 값이다 (001 research R5) */
public record AuthenticatedPrincipal(PrincipalType type, long id, Set<Role> roles) {

    public AuthenticatedPrincipal {
        roles = Set.copyOf(roles);
        // 001 FR-001: 회원은 운영자 역할을 가질 수 없음
        if (roles.stream().anyMatch(role -> role.principalType() != type)) {
            throw new IllegalArgumentException(type + "이 가질 수 없는 역할: " + roles);
        }
    }
}
