package com.gachibook.member.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.login.LoginFailureLimiter;
import com.gachibook.common.security.PrincipalType;
import com.gachibook.support.MemberApiTestBase;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;

class MemberLoginFailureTest extends MemberApiTestBase {

    private static final String WRONG = "Wrong-pass-1";

    @Autowired
    LoginFailureLimiter limiter;

    @Autowired
    TransactionTemplate transaction;

    @BeforeEach
    void member() {
        newMember(EMAIL);
    }

    @Test
    void 없는_이메일과_틀린_비밀번호를_구분할_수_없다() throws Exception {
        JsonNode wrong = expectError(login(new Web(), EMAIL, WRONG), 422, "LOGIN_FAILED");
        JsonNode unknown = expectError(login(new Web(), "none@example.com", WRONG), 422, "LOGIN_FAILED");

        for (String field : new String[] {"message", "fieldErrors", "details"}) {
            assertThat(unknown.get(field)).isEqualTo(wrong.get(field));
        }
        // 막히는 것도 같음
        for (String email : new String[] {EMAIL, "none@example.com"}) {
            fail(email, 4);
            expectBlocked(login(new Web(), email, WRONG), 600);
        }
    }

    @Test
    void 다섯_번_틀리면_맞는_비밀번호도_10분_동안_막는다() throws Exception {
        fail(EMAIL, 5);
        expectBlocked(login(new Web(), EMAIL, PASSWORD), 600);
        expectBlocked(login(new App(), "GACHI@example.com", PASSWORD), 600);

        time.advance(Duration.ofMinutes(10).minusSeconds(1));
        expectBlocked(login(new Web(), EMAIL, PASSWORD), 1);
        time.advance(Duration.ofSeconds(1));
        expectOk(login(new Web(), EMAIL, PASSWORD));
    }

    @Test
    void 막혀_있어도_이미_로그인한_기기는_쓸_수_있다() throws Exception {
        App app = new App();
        expectOk(login(app, EMAIL, PASSWORD));

        fail(EMAIL, 5);

        expectOk(app.me());
        expectOk(app.refresh());
    }

    @Test
    void 로그인하면_실패를_0부터_다시_센다() throws Exception {
        fail(EMAIL, 4);
        expectOk(login(new Web(), EMAIL, PASSWORD));
        assertThat(count("login_failure")).isZero();

        fail(EMAIL, 4);
        expectOk(login(new Web(), EMAIL, PASSWORD));
    }

    @Test
    void 같은_이메일의_운영자_횟수와_섞이지_않는다() throws Exception {
        transaction.executeWithoutResult(status -> {
            limiter.begin(PrincipalType.OPERATOR, EMAIL);
            for (int i = 0; i < 5; i++) {
                limiter.recordFailure(PrincipalType.OPERATOR, EMAIL);
            }
        });

        expectOk(login(new Web(), EMAIL, PASSWORD));

        // 운영자의 기록은 지우지 않음
        assertThat(jdbc.sql("select principal_type from login_failure").query(String.class).list())
                .containsExactly("OPERATOR");
    }

    @Test
    void 입력하지_않은_값은_실패로_세지_않는다() throws Exception {
        expectError(login(new Web(), "", PASSWORD), 400, "VALIDATION_FAILED");
        expectError(login(new Web(), EMAIL, ""), 400, "VALIDATION_FAILED");

        assertThat(count("login_failure")).isZero();
    }

    private void fail(String email, int times) throws Exception {
        Web web = new Web();
        for (int i = 0; i < times; i++) {
            expectError(login(web, email, WRONG), 422, "LOGIN_FAILED");
        }
    }

    private void expectBlocked(HttpResponse<String> response, long retryAfterSeconds) {
        assertThat(expectError(response, 429, "LOGIN_BLOCKED").at("/details/retryAfterSeconds").asLong())
                .isEqualTo(retryAfterSeconds);
    }
}
