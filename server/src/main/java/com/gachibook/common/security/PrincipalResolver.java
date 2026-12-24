package com.gachibook.common.security;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Optional;

/**
 * 요청의 토큰을 읽는 인터페이스
 *
 * <p>주체 종류마다 구현이 하나씩 있어야 한다. 운영자는 002가, 회원은 004가 만든다. 쿠키 이름은 주체 종류마다 달라야 한다(001 research R5).
 */
public interface PrincipalResolver {

    PrincipalType principalType();

    /** 토큰 해석. 토큰이 없거나 만료·위조되었으면 빈 값 */
    Optional<ResolvedToken> resolve(HttpServletRequest request);

    /**
     * 토큰에 담긴 주체
     *
     * @param type 토큰에 적힌 주체 종류. 그 영역의 종류와 다르면 로그인하지 않은 것으로 본다
     * @param source 토큰을 읽은 곳. 쿠키면 CSRF 검사 대상이다
     */
    record ResolvedToken(PrincipalType type, long id, Source source) {
    }

    enum Source {
        COOKIE,
        AUTHORIZATION_HEADER
    }
}
