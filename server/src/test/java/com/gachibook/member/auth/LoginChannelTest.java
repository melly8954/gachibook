package com.gachibook.member.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.login.AccessTokens;
import com.gachibook.common.login.LoginProperties;
import com.gachibook.member.account.Member;
import com.gachibook.support.MemberApiTestBase;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import tools.jackson.databind.JsonNode;

class LoginChannelTest extends MemberApiTestBase {

    private static final String[] ACCESS = {"Path=/api", "HttpOnly", "SameSite=Strict"};
    private static final String[] REFRESH = {"Path=/api/auth", "HttpOnly", "SameSite=Strict"};

    @Autowired
    LoginProperties properties;

    @Autowired
    AccessTokens tokens;

    private Member member;

    @BeforeEach
    void member() {
        member = newMember(EMAIL);
    }

    @Test
    void 웹은_쿠키만_받고_본문에는_토큰이_없다() throws Exception {
        Web web = new Web();
        HttpResponse<String> response = login(web, "GACHI@example.com", PASSWORD);

        expectNoTokens(response);
        // 만료 시각이 없어 브라우저를 닫으면 사라짐
        Map<String, List<String>> cookies = loginCookies(response);
        assertThat(cookies).containsOnlyKeys("gb_member_access", "gb_member_refresh");
        assertThat(cookies.get("gb_member_access")).containsExactlyInAnyOrder(ACCESS);
        assertThat(cookies.get("gb_member_refresh")).containsExactlyInAnyOrder(REFRESH);
        assertThat(expectOk(web.me()).get("id").asLong()).isEqualTo(member.getId());
        expectNoTokens(web.refresh());
    }

    @Test
    void 로그인_유지를_고르면_쿠키가_14일_동안_남는다() throws Exception {
        assertThat(loginCookies(login(new Web(), EMAIL, PASSWORD, true)).values())
                .allSatisfy(attributes -> assertThat(attributes).contains("Max-Age=1209600"));
        assertThat(kind()).isEqualTo("WEB_REMEMBER");
    }

    @Test
    void 앱은_본문으로만_받고_로그인_유지_선택을_무시한다() throws Exception {
        App app = new App();
        HttpResponse<String> response = login(app, EMAIL, PASSWORD, false);

        expectOk(response);
        assertThat(loginCookies(response)).isEmpty();
        assertThat(app.accessToken()).isNotEmpty();
        assertThat(app.refreshToken()).hasSizeGreaterThanOrEqualTo(43);
        assertThat(kind()).isEqualTo("APP");
        expectOk(app.me());

        String refreshToken = app.refreshToken();
        HttpResponse<String> refreshed = app.refresh();
        expectOk(refreshed);
        assertThat(loginCookies(refreshed)).isEmpty();
        // 갱신해도 갱신 토큰은 바뀌지 않음
        assertThat(app.refreshToken()).isEqualTo(refreshToken);
    }

    @Test
    void 로그인_유지를_보내지_않으면_고르지_않은_것이다() throws Exception {
        String form = body(Map.of("email", EMAIL, "password", PASSWORD));

        expectOk(new Web().post(AUTH + "login", form));

        assertThat(kind()).isEqualTo("WEB");
    }

    @Test
    void Authorization_헤더가_있으면_쿠키를_보지_않는다() throws Exception {
        Web web = new Web();
        expectOk(login(web, EMAIL, PASSWORD));
        String access = "gb_member_access=" + web.cookie("gb_member_access");

        expectOk(get(ME, request -> request.header("Cookie", access)));
        for (String authorization : new String[] {"Bearer wrong", "Basic YTpi", "Bearer "}) {
            expectError(get(ME, request -> request.header("Cookie", access).header("Authorization", authorization)),
                    401, "UNAUTHENTICATED");
        }
    }

    @Test
    void 웹이_본문으로_보낸_갱신_토큰은_받지_않는다() throws Exception {
        App app = new App();
        expectOk(login(app, EMAIL, PASSWORD));

        expectError(new Web().post(AUTH + "refresh", body(Map.of("refreshToken", app.refreshToken()))),
                401, "UNAUTHENTICATED");
    }

    @Test
    void 설정을_켜면_HTTPS에서만_보낸다() {
        LoginProperties secure = new LoginProperties(properties.jwtSecret(), properties.otpEncryptionKey(), true);
        var login = new MemberSessionService.Login(member.getId(), UUID.randomUUID(), SessionKind.WEB, "refresh");

        HttpHeaders headers = new LoginResponses(secure, tokens)
                .loggedIn(new MockHttpServletRequest(), HttpStatus.OK, login).getHeaders();

        assertThat(headers.get(HttpHeaders.SET_COOKIE)).hasSize(2)
                .allSatisfy(cookie -> assertThat(cookie).contains("; Secure"));
    }

    private void expectNoTokens(HttpResponse<String> response) {
        JsonNode data = expectOk(response);
        assertThat(data.propertyNames()).containsExactly("tokens");
        assertThat(data.get("tokens").isNull()).isTrue();
    }

    private String kind() {
        return jdbc.sql("select kind from member_session").query(String.class).single();
    }

    private static Map<String, List<String>> loginCookies(HttpResponse<String> response) {
        return response.headers().allValues("Set-Cookie").stream().filter(cookie -> cookie.startsWith("gb_"))
                .collect(Collectors.toMap(cookie -> cookie.substring(0, cookie.indexOf('=')),
                        cookie -> List.of(cookie.substring(cookie.indexOf(';') + 2).split("; "))));
    }
}
