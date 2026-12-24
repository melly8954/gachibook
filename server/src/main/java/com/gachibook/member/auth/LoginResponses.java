package com.gachibook.member.auth;

import com.gachibook.common.login.AccessTokens;
import com.gachibook.common.login.LoginProperties;
import com.gachibook.common.response.ApiResult;
import com.gachibook.common.security.AppClient;
import com.gachibook.common.security.PrincipalType;
import com.gachibook.member.auth.MemberSessionService.Login;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.util.WebUtils;

/** 토큰을 주고받는 방법. 웹은 쿠키로, 앱은 본문으로 한다 (004 research R1, R2) */
@Component
public class LoginResponses {

    static final String ACCESS = "gb_member_access";
    static final String REFRESH = "gb_member_refresh";
    private static final String ACCESS_PATH = "/api";
    private static final String REFRESH_PATH = "/api/auth";

    public record LoginTokens(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String accessToken,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String refreshToken) {

        // 토큰이 로그에 남지 않게 함
        @Override
        public String toString() {
            return "LoginTokens[가림]";
        }
    }

    public record LoginResponse(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"object", "null"},
                    description = "앱에만 담는다. 웹은 쿠키로 받으므로 null") LoginTokens tokens) {
    }

    private final LoginProperties properties;
    private final AccessTokens accessTokens;

    public LoginResponses(LoginProperties properties, AccessTokens accessTokens) {
        this.properties = properties;
        this.accessTokens = accessTokens;
    }

    /** 요청에 담긴 갱신 토큰. 앱의 쿠키와 웹의 본문은 읽지 않는다. 없으면 null */
    static String refreshToken(HttpServletRequest request, String bodyToken) {
        if (AppClient.isApp(request)) {
            return bodyToken;
        }
        Cookie cookie = WebUtils.getCookie(request, REFRESH);
        return cookie == null ? null : cookie.getValue();
    }

    /** 새로 로그인하는 브라우저에 남아 있던 갱신 토큰. 앱이거나 없으면 null */
    public static String previousToken(HttpServletRequest request) {
        return refreshToken(request, null);
    }

    /** 요청한 곳에 맞는 로그인 종류. 앱은 늘 유지하므로 선택을 보지 않는다 */
    public static SessionKind kindOf(HttpServletRequest request, boolean remember) {
        if (AppClient.isApp(request)) {
            return SessionKind.APP;
        }
        return remember ? SessionKind.WEB_REMEMBER : SessionKind.WEB;
    }

    /** 로그인이나 갱신의 응답. 갱신할 때도 쿠키를 다시 만들어 남은 기한을 늘린다 */
    public ResponseEntity<ApiResult<LoginResponse>> loggedIn(HttpServletRequest request, HttpStatus status,
            Login login) {
        String accessToken = accessTokens.issue(PrincipalType.MEMBER, login.memberId(), login.sessionId());
        if (AppClient.isApp(request)) {
            return ResponseEntity.status(status)
                    .body(ApiResult.ok(new LoginResponse(new LoginTokens(accessToken, login.refreshToken()))));
        }
        // 로그인 유지를 고르지 않으면 만료 시각을 적지 않아 브라우저를 닫을 때 사라짐
        Duration maxAge = login.kind() == SessionKind.WEB_REMEMBER ? login.kind().idleTimeout() : null;
        return ResponseEntity.status(status)
                .header(HttpHeaders.SET_COOKIE, cookie(ACCESS, accessToken, ACCESS_PATH, maxAge),
                        cookie(REFRESH, login.refreshToken(), REFRESH_PATH, maxAge))
                .body(ApiResult.ok(new LoginResponse(null)));
    }

    /** 로그아웃과 탈퇴의 응답. 웹은 쿠키를 지운다 */
    public <T> ResponseEntity<ApiResult<T>> loggedOut(HttpServletRequest request, ApiResult<T> body) {
        if (AppClient.isApp(request)) {
            return ResponseEntity.ok(body);
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie(ACCESS, "", ACCESS_PATH, Duration.ZERO),
                        cookie(REFRESH, "", REFRESH_PATH, Duration.ZERO))
                .body(body);
    }

    private String cookie(String name, String value, String path, Duration maxAge) {
        ResponseCookie.ResponseCookieBuilder cookie = ResponseCookie.from(name, value).path(path).httpOnly(true)
                .sameSite("Strict").secure(properties.cookieSecure());
        return (maxAge == null ? cookie : cookie.maxAge(maxAge)).build().toString();
    }
}
