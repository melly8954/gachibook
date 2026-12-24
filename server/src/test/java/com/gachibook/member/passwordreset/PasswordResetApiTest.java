package com.gachibook.member.passwordreset;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.ConcurrentRequests;
import com.gachibook.support.MemberApiTestBase;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PasswordResetApiTest extends MemberApiTestBase {

    private final App client = new App();

    @BeforeEach
    void member() {
        newMember(EMAIL);
    }

    // 수용 시나리오 1, SC-002
    @Test
    void 재설정하면_모든_기기가_로그아웃되고_새_비밀번호로_로그인한다() throws Exception {
        Web web = new Web();
        App app = new App();
        expectOk(login(web, EMAIL, PASSWORD));
        expectOk(login(app, EMAIL, PASSWORD));

        assertThat(expectOk(requestReset(client, "GACHI@example.com")).get("resendAfterSeconds").asLong())
                .isEqualTo(60);
        String token = resetTokenFromMail(EMAIL);
        expectOk(web.me());
        expectOk(confirmReset(new Web(), token, NEW_PASSWORD));

        expectLoggedOut(web);
        expectLoggedOut(app);
        assertThat(count("member_session")).isZero();
        expectError(login(web, EMAIL, PASSWORD), 422, "LOGIN_FAILED");
        expectOk(login(web, EMAIL, NEW_PASSWORD));
    }

    @Test
    void 링크는_한_번만_쓸_수_있고_확인만_하면_남는다() throws Exception {
        String token = resetToken(EMAIL);
        for (int i = 0; i < 3; i++) {
            expectOk(verify(token));
        }

        expectOk(confirmReset(client, token, NEW_PASSWORD));

        expectInvalidLink(token);
        assertThat(count("password_reset")).isZero();
    }

    @Test
    void 링크는_30분_동안만_쓸_수_있다() throws Exception {
        String token = resetToken(EMAIL);

        time.advance(Duration.ofMinutes(30));
        expectInvalidLink(token);

        time.advance(Duration.ofSeconds(-1));
        expectOk(verify(token));
        expectOk(confirmReset(client, token, NEW_PASSWORD));
    }

    @Test
    void 새로_요청하면_옛_링크는_쓸_수_없다() throws Exception {
        String old = resetToken(EMAIL);
        time.advance(Duration.ofSeconds(60));
        String next = resetToken(EMAIL);

        expectInvalidLink(old);
        expectOk(confirmReset(client, next, NEW_PASSWORD));
    }

    @Test
    void 잘못된_입력은_거절하고_링크는_남는다() throws Exception {
        String token = resetToken(EMAIL);

        for (String password : new String[] {"", "short1!", "abcdefgh1", "Aa1!" + "a".repeat(69)}) {
            assertThat(expectError(confirmReset(client, token, password), 400, "VALIDATION_FAILED")
                    .at("/fieldErrors/0/field").asString()).isEqualTo("newPassword");
        }
        expectError(verify(""), 400, "VALIDATION_FAILED");
        expectInvalidLink("wrong");
        expectOk(confirmReset(client, token, NEW_PASSWORD));
    }

    @Test
    void 연속_실패로_막힌_회원은_재설정하면_바로_로그인된다() throws Exception {
        for (int i = 0; i < 5; i++) {
            expectError(login(client, EMAIL, "Wrong-pass-1"), 422, "LOGIN_FAILED");
        }
        expectError(login(client, EMAIL, PASSWORD), 429, "LOGIN_BLOCKED");

        expectOk(confirmReset(client, resetToken(EMAIL), NEW_PASSWORD));

        expectOk(login(client, EMAIL, NEW_PASSWORD));
    }

    @Test
    void 같은_링크로_동시에_제출하면_하나만_성공한다() throws Exception {
        String token = resetToken(EMAIL);
        Callable<HttpResponse<String>> confirm = () -> confirmReset(new App(), token, NEW_PASSWORD);

        assertThat(ConcurrentRequests.together(Collections.nCopies(4, confirm)).stream().map(HttpResponse::statusCode))
                .containsExactlyInAnyOrder(200, 422, 422, 422);
    }

    @Test
    void 토큰은_원래_값으로_저장하지_않는다() throws Exception {
        String token = resetToken(EMAIL);

        assertThat(jdbc.sql("select token_hash::text from password_reset").query(String.class).single())
                .doesNotContain(token);
    }

    private HttpResponse<String> verify(String token) throws Exception {
        return client.post(AUTH + "password-resets/verify", body(Map.of("token", token)));
    }

    private void expectInvalidLink(String token) throws Exception {
        expectError(verify(token), 422, "PASSWORD_RESET_LINK_INVALID");
        expectError(confirmReset(client, token, NEW_PASSWORD), 422, "PASSWORD_RESET_LINK_INVALID");
    }
}
