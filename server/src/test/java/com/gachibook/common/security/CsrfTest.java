package com.gachibook.common.security;

import static com.gachibook.common.security.PrincipalType.MEMBER;
import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.ApiTestBase;
import com.gachibook.support.FakeAccountStatusReader.HostStatus;
import com.gachibook.support.TestAuthentication;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CsrfTest extends ApiTestBase {

    private static final String LOGIN = TestAuthentication.token(MEMBER, 5);

    @BeforeEach
    void accounts() {
        members.putMember(5, HostStatus.NONE);
    }

    @Test
    void 쿠키로_로그인한_변경_요청은_토큰이_없으면_막는다() throws Exception {
        expectError(send("DELETE", "/api/probe", cookie(MEMBER, 5)), 403, "CSRF_INVALID");
    }

    @Test
    void 토큰이_맞지_않으면_막는다() throws Exception {
        expectError(send("DELETE", "/api/probe", request -> cookie(MEMBER, LOGIN + "; XSRF-TOKEN=" + csrfToken())
                .apply(request).header("X-XSRF-TOKEN", "wrong")), 403, "CSRF_INVALID");
    }

    @Test
    void 조회로_받은_토큰을_헤더로_보내면_통과한다() throws Exception {
        String token = csrfToken();

        expectOk(send("DELETE", "/api/probe", request -> cookie(MEMBER, LOGIN + "; XSRF-TOKEN=" + token)
                .apply(request).header("X-XSRF-TOKEN", token)));
    }

    @Test
    void Authorization_헤더로_로그인한_요청은_검사하지_않는다() throws Exception {
        expectOk(send("DELETE", "/api/probe", bearer(MEMBER, 5)));
    }

    @Test
    void 로그인으로_쓰이지_않은_Authorization_헤더로는_검사를_피할_수_없다() throws Exception {
        expectError(send("DELETE", "/api/probe", request -> cookie(MEMBER, 5).apply(request)
                .header("Authorization", "Basic dXNlcjpwYXNz")), 403, "CSRF_INVALID");
    }

    @Test
    void 로그인하지_않은_변경_요청은_401이다() throws Exception {
        expectError(send("DELETE", "/api/probe", request -> request), 401, "UNAUTHENTICATED");
    }

    private String csrfToken() {
        try {
            HttpResponse<String> response = get("/api/probe/me", cookie(MEMBER, 5));
            String cookie = response.headers().allValues("Set-Cookie").stream()
                    .filter(value -> value.startsWith("XSRF-TOKEN=")).findFirst().orElseThrow();
            // 웹의 JavaScript가 읽어 헤더로 보내야 하는 값
            assertThat(cookie).doesNotContainIgnoringCase("HttpOnly");
            return cookie.substring("XSRF-TOKEN=".length(), cookie.indexOf(';'));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
