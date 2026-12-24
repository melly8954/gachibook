package com.gachibook.operator.auth;

import com.gachibook.common.login.AccessTokens;
import com.gachibook.common.security.PrincipalResolver;
import com.gachibook.common.security.PrincipalType;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.web.util.WebUtils;

/**
 * 운영자의 접근 토큰 해석
 *
 * <p>로그인 단계를 모두 마친 로그인만 주체로 인정한다. 그래서 로그인 단계 API를 뺀 모든 관리자 API가 401로 막힌다(002 research R2).
 */
@Component
public class OperatorPrincipalResolver implements PrincipalResolver {

    private static final String SESSION_ID = OperatorPrincipalResolver.class.getName() + ".SESSION_ID";

    private final AccessTokens tokens;
    private final OperatorSessionService sessions;

    public OperatorPrincipalResolver(AccessTokens tokens, OperatorSessionService sessions) {
        this.tokens = tokens;
        this.sessions = sessions;
    }

    @Override
    public PrincipalType principalType() {
        return PrincipalType.OPERATOR;
    }

    @Override
    public Optional<ResolvedToken> resolve(HttpServletRequest request) {
        Cookie cookie = WebUtils.getCookie(request, OperatorCookies.ACCESS);
        if (cookie == null) {
            return Optional.empty();
        }
        // 토큰 갱신만 되풀이하는 화면이 자동 로그아웃을 막지 않게 로그인 단계 API는 사용으로 치지 않음 (002 research R3)
        boolean use = !request.getRequestURI().startsWith(OperatorCookies.AUTH_PATH + "/");
        return tokens.read(cookie.getValue(), PrincipalType.OPERATOR)
                .filter(token -> sessions.authenticate(token.sessionId(), token.principalId(), use))
                .map(token -> {
                    request.setAttribute(SESSION_ID, token.sessionId());
                    return new ResolvedToken(PrincipalType.OPERATOR, token.principalId(), Source.COOKIE);
                });
    }

    /** 지금 요청의 로그인 기록 ID. 로그인한 운영자의 요청에서만 부른다 */
    public static UUID currentSessionId(HttpServletRequest request) {
        return (UUID) request.getAttribute(SESSION_ID);
    }
}
