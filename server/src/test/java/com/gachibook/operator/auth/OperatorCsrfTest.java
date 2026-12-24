package com.gachibook.operator.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.login.AccessTokens;
import com.gachibook.common.login.LoginProperties;
import com.gachibook.common.security.Role;
import com.gachibook.support.OperatorApiTestBase;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;

class OperatorCsrfTest extends OperatorApiTestBase {

    private static final String EMAIL = "a@gachibook.example";

    @Autowired
    LoginProperties properties;

    @Autowired
    AccessTokens tokens;

    @Test
    void CSRF_헤더가_없으면_로그인_단계도_막는다() throws Exception {
        Browser browser = enrolled(EMAIL, Role.CONTENT).browser().withoutCsrf();

        expectError(new Browser().withoutCsrf().login(EMAIL, PASSWORD), 403, "CSRF_INVALID");
        expectError(browser.otp("123456"), 403, "CSRF_INVALID");
        expectError(browser.changePassword(PASSWORD, "Other-pass-1"), 403, "CSRF_INVALID");
        expectError(browser.startEnrollment(), 403, "CSRF_INVALID");
        expectError(browser.confirmEnrollment("123456"), 403, "CSRF_INVALID");
        expectError(browser.refresh(), 403, "CSRF_INVALID");
        expectError(browser.logout(), 403, "CSRF_INVALID");
        expectError(browser.changeMyPassword(PASSWORD, "Other-pass-1"), 403, "CSRF_INVALID");
        expectOk(browser.me());
    }

    @Test
    void 거절_응답이_준_쿠키로_다시_보내면_통과한다() throws Exception {
        newAccount(EMAIL, Role.CONTENT);
        HttpResponse<String> denied = new Browser().withoutCsrf().login(EMAIL, TEMP_PASSWORD);
        String cookie = denied.headers().firstValue("Set-Cookie").orElseThrow();
        String token = cookie.substring("XSRF-TOKEN=".length(), cookie.indexOf(';'));

        expectOk(sendJson("POST", "/api/admin/auth/login",
                request -> request.header("Cookie", "XSRF-TOKEN=" + token).header("X-XSRF-TOKEN", token),
                "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(EMAIL, TEMP_PASSWORD)));
    }

    @Test
    void 로그인_쿠키의_범위와_속성() throws Exception {
        newAccount(EMAIL, Role.CONTENT);
        Map<String, List<String>> cookies = new Browser().login(EMAIL, TEMP_PASSWORD).headers().allValues("Set-Cookie")
                .stream().filter(cookie -> cookie.startsWith("gb_"))
                .collect(Collectors.toMap(cookie -> cookie.substring(0, cookie.indexOf('=')),
                        cookie -> List.of(cookie.substring(cookie.indexOf(';') + 2).split("; "))));

        assertThat(cookies).containsOnlyKeys("gb_operator_access", "gb_operator_refresh");
        // 만료 시각이 없어 브라우저를 닫으면 사라짐
        assertThat(cookies.get("gb_operator_access"))
                .containsExactlyInAnyOrder("Path=/api/admin", "HttpOnly", "SameSite=Strict");
        assertThat(cookies.get("gb_operator_refresh"))
                .containsExactlyInAnyOrder("Path=/api/admin/auth", "HttpOnly", "SameSite=Strict");
    }

    @Test
    void 설정을_켜면_HTTPS에서만_보낸다() {
        LoginProperties secure = new LoginProperties(properties.jwtSecret(), properties.otpEncryptionKey(), true);
        HttpHeaders headers = new HttpHeaders();
        new OperatorCookies(secure, tokens).writeLogin(headers, 1, UUID.randomUUID(), "refresh");

        assertThat(headers.get(HttpHeaders.SET_COOKIE)).hasSize(2)
                .allSatisfy(cookie -> assertThat(cookie).contains("; Secure"));
    }
}
