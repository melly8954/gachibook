package com.gachibook.member.auth;

import com.gachibook.common.login.AccessTokens;
import com.gachibook.common.security.PrincipalResolver;
import com.gachibook.common.security.PrincipalType;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.util.WebUtils;

/** 회원의 접근 토큰 해석. Authorization 헤더가 있으면 그것만 읽고 쿠키는 보지 않는다 (004 research R2) */
@Component
public class MemberPrincipalResolver implements PrincipalResolver {

    /** 새 알림을 바로 받는 연결. 열어 두기만 해도 로그인이 연장되지 않게 사용 시각을 적지 않는다 (009 FR-006, research R9) */
    public static final String CUSTOMER_STREAM = "/api/notifications/stream";
    public static final String HOST_STREAM = "/api/host/notifications/stream";

    private static final Set<String> BACKGROUND_PATHS = Set.of(CUSTOMER_STREAM, HOST_STREAM);
    private static final String SESSION_ID = MemberPrincipalResolver.class.getName() + ".SESSION_ID";
    private static final String BEARER = "Bearer ";

    private final AccessTokens tokens;
    private final MemberSessionService sessions;

    public MemberPrincipalResolver(AccessTokens tokens, MemberSessionService sessions) {
        this.tokens = tokens;
        this.sessions = sessions;
    }

    @Override
    public PrincipalType principalType() {
        return PrincipalType.MEMBER;
    }

    @Override
    public Optional<ResolvedToken> resolve(HttpServletRequest request) {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization != null) {
            return authorization.startsWith(BEARER)
                    ? resolve(request, authorization.substring(BEARER.length()), Source.AUTHORIZATION_HEADER)
                    : Optional.empty();
        }
        Cookie cookie = WebUtils.getCookie(request, LoginResponses.ACCESS);
        return cookie == null ? Optional.empty() : resolve(request, cookie.getValue(), Source.COOKIE);
    }

    private Optional<ResolvedToken> resolve(HttpServletRequest request, String token, Source source) {
        boolean background = BACKGROUND_PATHS.contains(request.getServletPath());
        return tokens.read(token, PrincipalType.MEMBER)
                .filter(read -> sessions.authenticate(read.sessionId(), read.principalId(), background))
                .map(read -> {
                    request.setAttribute(SESSION_ID, read.sessionId());
                    return new ResolvedToken(PrincipalType.MEMBER, read.principalId(), source);
                });
    }

    /** 지금 요청의 로그인 기록 ID. 로그인한 회원의 요청에서만 부른다 */
    public static UUID currentSessionId(HttpServletRequest request) {
        return (UUID) request.getAttribute(SESSION_ID);
    }
}
