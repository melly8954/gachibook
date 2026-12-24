package com.gachibook.common.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** CSRF 토큰의 쿠키와 헤더 이름. 값은 002·004가 로그인 방식과 함께 정한다 (001 api-common 1장) */
@ConfigurationProperties("gachibook.security.csrf")
public record CsrfProperties(String cookieName, String headerName) {
}
