package com.gachibook.common.security;

import com.gachibook.common.security.PrincipalResolver.ResolvedToken;
import com.gachibook.common.security.PrincipalResolver.Source;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 요청마다 역할과 계정 상태를 다시 읽어 로그인 주체를 만드는 필터 (001 research R5)
 *
 * <p>로그인을 확인하지 못하면 거부하지 않고 로그인하지 않은 채로 넘긴다. 401은 보안 규칙이 낸다.
 * 그래야 만료된 로그인을 가진 방문자도 공개 API를 쓸 수 있다.
 */
class AccountStatusFilter extends OncePerRequestFilter {

    private static final RequestMatcher ADMIN = PathPatternRequestMatcher.pathPattern(SecurityConfig.ADMIN_PATHS);
    private static final RequestMatcher API = PathPatternRequestMatcher.pathPattern(SecurityConfig.API_PATHS);

    private final Map<PrincipalType, PrincipalResolver> resolvers;
    private final Map<PrincipalType, AccountStatusReader> readers;
    private final RequestAttributeSecurityContextRepository contexts = new RequestAttributeSecurityContextRepository();

    AccountStatusFilter(Collection<PrincipalResolver> resolvers, Collection<AccountStatusReader> readers) {
        this.resolvers = byType(resolvers, PrincipalResolver::principalType);
        this.readers = byType(readers, AccountStatusReader::principalType);
    }

    // 같은 종류의 구현이 둘이면 어느 쪽이 판단할지 알 수 없으므로 서버를 띄우지 않는다
    private static <T> Map<PrincipalType, T> byType(Collection<T> items, Function<T, PrincipalType> type) {
        return items.stream().collect(Collectors.toUnmodifiableMap(type, Function.identity()));
    }

    /** 쿠키로 로그인한 요청인지 여부. CSRF 검사 대상을 고르는 데 쓴다 */
    static boolean isCookieLogin(Authentication authentication) {
        return authentication != null && authentication.getDetails() == Source.COOKIE;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        for (PrincipalType type : acceptedTypes(request)) {
            Optional<Authentication> authentication = authenticate(request, type);
            if (authentication.isPresent()) {
                SecurityContext context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(authentication.get());
                SecurityContextHolder.setContext(context);
                // 비동기 응답으로 다시 들어온 요청도 같은 로그인으로 판단하기 위한 저장
                contexts.saveContext(context, request, response);
                break;
            }
        }
        chain.doFilter(request, response);
    }

    // API 밖의 경로는 영역이 없으므로 어느 로그인이든 "로그인함"으로 본다 (api-common 1장: 로그인했으면 403)
    private static List<PrincipalType> acceptedTypes(HttpServletRequest request) {
        if (ADMIN.matches(request)) {
            return List.of(PrincipalType.OPERATOR);
        }
        return API.matches(request)
                ? List.of(PrincipalType.MEMBER)
                : List.of(PrincipalType.MEMBER, PrincipalType.OPERATOR);
    }

    // 구현이 아직 없는 주체 종류(002·004 이전)는 로그인할 수 없는 것으로 처리
    private Optional<Authentication> authenticate(HttpServletRequest request, PrincipalType type) {
        PrincipalResolver resolver = resolvers.get(type);
        AccountStatusReader reader = readers.get(type);
        if (resolver == null || reader == null) {
            return Optional.empty();
        }
        return resolver.resolve(request)
                .filter(token -> token.type() == type)
                .flatMap(token -> reader.readRoles(token.id())
                        .map(roles -> toAuthentication(new AuthenticatedPrincipal(type, token.id(), roles), token)));
    }

    private static Authentication toAuthentication(AuthenticatedPrincipal principal, ResolvedToken token) {
        var authorities = principal.roles().stream().map(role -> new SimpleGrantedAuthority("ROLE_" + role)).toList();
        var authentication = UsernamePasswordAuthenticationToken.authenticated(principal, null, authorities);
        authentication.setDetails(token.source());
        return authentication;
    }
}
