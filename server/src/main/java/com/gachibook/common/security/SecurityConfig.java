package com.gachibook.common.security;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

/**
 * 서버 전체의 보안 규칙. 규칙에 없는 요청은 거부한다 (001 FR-002, research R5)
 *
 * <p>로그인 없이 여는 API는 여기에 적지 않고 {@link PublicApis}에 적는다.
 * 관리자 API에는 {@link AnyOperator}, {@link BackofficeOnly}, {@link CmsOnly}, {@link SuperAdminOnly} 가운데 하나를 단다.
 */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
@EnableConfigurationProperties(CsrfProperties.class)
public class SecurityConfig {

    static final String API_PATHS = "/api/**";
    static final String ADMIN_PATHS = "/api/admin/**";
    private static final RequestMatcher ADMIN_LOGIN =
            PathPatternRequestMatcher.pathPattern("/api/admin/auth/**");
    private static final RequestMatcher MEMBER_LOGIN = PathPatternRequestMatcher.pathPattern("/api/auth/**");
    private static final String HOST_PATHS = "/api/host/**";
    private static final String[] API_DOCS_PATHS =
            {"/v3/api-docs", "/v3/api-docs/**", "/v3/api-docs.yaml", "/swagger-ui.html", "/swagger-ui/**"};

    // 테스트가 시험용 목록으로 바꿔 끼울 수 있게 빈으로 둠
    @Bean
    PublicApis publicApis() {
        return PublicApis.ALL;
    }

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http,
            ObjectProvider<PrincipalResolver> resolvers,
            ObjectProvider<AccountStatusReader> readers,
            PublicApis publicApis,
            ApiAuthenticationEntryPoint entryPoint,
            ApiAccessDeniedHandler accessDeniedHandler,
            CsrfProperties csrf,
            @Value("${gachibook.storage.serve-local-files}") boolean serveLocalFiles,
            @Value("${springdoc.api-docs.enabled}") boolean apiDocs) {
        return http
                // CSRF 검사가 로그인 방법(쿠키, 헤더)을 알아야 하므로 그보다 앞에 둠
                .addFilterBefore(new AccountStatusFilter(resolvers.stream().toList(), readers.stream().toList()),
                        CsrfFilter.class)
                .csrf(config -> config.spa()
                        .csrfTokenRepository(csrfTokens(csrf))
                        .requireCsrfProtectionMatcher(cookieChange()))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .authorizeHttpRequests(rules -> {
                    // 예외가 401·403으로 바뀌지 않고 원래 상태 코드로 나가게 함
                    rules.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll();
                    rules.requestMatchers("/error").permitAll();
                    rules.requestMatchers(HttpMethod.GET, "/actuator/health").permitAll();
                    if (serveLocalFiles) {
                        rules.requestMatchers(HttpMethod.GET, "/files/**").permitAll();
                    }
                    if (apiDocs) {
                        rules.requestMatchers(HttpMethod.GET, API_DOCS_PATHS).permitAll();
                    }
                    publicApis.apis()
                            .forEach(api -> rules.requestMatchers(api.method(), api.pattern()).permitAll());
                    rules.requestMatchers(ADMIN_PATHS).access(loggedInAs(PrincipalType.OPERATOR));
                    rules.requestMatchers(HOST_PATHS).hasRole(Role.HOST.name());
                    rules.requestMatchers(API_PATHS).access(loggedInAs(PrincipalType.MEMBER));
                    rules.anyRequest().denyAll();
                })
                .build();
    }

    private static AuthorizationManager<RequestAuthorizationContext> loggedInAs(PrincipalType type) {
        return (authentication, context) -> new AuthorizationDecision(
                authentication.get().getPrincipal() instanceof AuthenticatedPrincipal principal
                        && principal.type() == type);
    }

    // 웹의 JavaScript가 쿠키 값을 읽어 헤더로 보내야 하므로 HttpOnly를 끔
    private static CookieCsrfTokenRepository csrfTokens(CsrfProperties csrf) {
        CookieCsrfTokenRepository tokens = CookieCsrfTokenRepository.withHttpOnlyFalse();
        tokens.setCookieName(csrf.cookieName());
        tokens.setHeaderName(csrf.headerName());
        return tokens;
    }

    // 쿠키는 브라우저가 저절로 보내지만 Authorization 헤더는 그렇지 않아 위조 요청에 쓰일 수 없음
    // 운영자 로그인 단계는 로그인 주체가 없어도 쿠키로 처리하므로 함께 검사 (002 research R3)
    private static RequestMatcher cookieChange() {
        return request -> CsrfFilter.DEFAULT_CSRF_MATCHER.matches(request) && changesByCookie(request);
    }

    private static boolean changesByCookie(HttpServletRequest request) {
        // 회원 로그인 API는 앱이면 쿠키를 읽지 않음. 다른 사이트는 이 헤더를 붙여 보낼 수 없음 (004 research R2)
        if (MEMBER_LOGIN.matches(request)) {
            return !AppClient.isApp(request);
        }
        return ADMIN_LOGIN.matches(request)
                || AccountStatusFilter.isCookieLogin(SecurityContextHolder.getContext().getAuthentication());
    }
}
