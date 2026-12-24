package com.gachibook.support;

import com.gachibook.common.security.PrincipalResolver;
import com.gachibook.common.security.PrincipalType;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Optional;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.web.util.WebUtils;

/** 테스트 전용 로그인. 토큰은 "MEMBER-5"처럼 주체 종류와 ID다. 실제 회원 토큰은 004가 만든다 */
@TestConfiguration(proxyBeanMethods = false)
public class TestAuthentication {

    private static final String BEARER = "Bearer ";

    public static String token(PrincipalType type, long id) {
        return type + "-" + id;
    }

    public static String cookieName(PrincipalType type) {
        return "TEST_" + type;
    }

    @Bean
    PrincipalResolver testMemberResolver() {
        return new TestResolver(PrincipalType.MEMBER);
    }

    // 운영자용은 실제 구현이 있어 ApiTestBase가 바꿔 끼움
    static PrincipalResolver operatorResolver() {
        return new TestResolver(PrincipalType.OPERATOR);
    }

    private record TestResolver(PrincipalType principalType) implements PrincipalResolver {

        @Override
        public Optional<ResolvedToken> resolve(HttpServletRequest request) {
            String header = request.getHeader("Authorization");
            if (header != null && header.startsWith(BEARER)) {
                return Optional.of(parse(header.substring(BEARER.length()), Source.AUTHORIZATION_HEADER));
            }
            Cookie cookie = WebUtils.getCookie(request, cookieName(principalType));
            return Optional.ofNullable(cookie).map(c -> parse(c.getValue(), Source.COOKIE));
        }

        // 일부러 주체 종류를 거르지 않는다. 다른 종류를 막는 것은 서버 필터의 책임이다
        private static ResolvedToken parse(String token, Source source) {
            String[] parts = token.split("-");
            return new ResolvedToken(PrincipalType.valueOf(parts[0]), Long.parseLong(parts[1]), source);
        }
    }
}
