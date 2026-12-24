package com.gachibook.common.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** CSRF 토큰의 쿠키와 헤더 이름. 회원과 운영자 로그인이 함께 쓴다 (002 research R3) */
@ConfigurationProperties("gachibook.security.csrf")
public record CsrfProperties(String cookieName, String headerName) {
}
