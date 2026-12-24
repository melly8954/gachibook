package com.gachibook.operator.auth;

import com.gachibook.common.login.AccessTokens;
import com.gachibook.common.login.LoginProperties;
import com.gachibook.common.security.PrincipalType;
import java.time.Duration;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/** 운영자 로그인 쿠키 (002 research R3) */
@Component
public class OperatorCookies {

    static final String ACCESS = "gb_operator_access";
    static final String REFRESH = "gb_operator_refresh";
    static final String AUTH_PATH = "/api/admin/auth";
    private static final String ACCESS_PATH = "/api/admin";

    private final LoginProperties properties;
    private final AccessTokens tokens;

    public OperatorCookies(LoginProperties properties, AccessTokens tokens) {
        this.properties = properties;
        this.tokens = tokens;
    }

    void writeLogin(HttpHeaders headers, long operatorId, UUID sessionId, String refreshToken) {
        writeAccess(headers, operatorId, sessionId);
        add(headers, cookie(REFRESH, refreshToken, AUTH_PATH));
    }

    void writeAccess(HttpHeaders headers, long operatorId, UUID sessionId) {
        add(headers, cookie(ACCESS, tokens.issue(PrincipalType.OPERATOR, operatorId, sessionId), ACCESS_PATH));
    }

    void clear(HttpHeaders headers) {
        add(headers, cookie(ACCESS, "", ACCESS_PATH).maxAge(Duration.ZERO));
        add(headers, cookie(REFRESH, "", AUTH_PATH).maxAge(Duration.ZERO));
    }

    // 만료 시각을 적지 않아 브라우저를 닫으면 사라짐 (002 FR-004)
    private ResponseCookie.ResponseCookieBuilder cookie(String name, String value, String path) {
        return ResponseCookie.from(name, value).path(path).httpOnly(true).sameSite("Strict")
                .secure(properties.cookieSecure());
    }

    private static void add(HttpHeaders headers, ResponseCookie.ResponseCookieBuilder cookie) {
        headers.add(HttpHeaders.SET_COOKIE, cookie.build().toString());
    }
}
