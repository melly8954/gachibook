package com.gachibook.member.signup;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.ConcurrentRequests;
import com.gachibook.support.MemberApiTestBase;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class EmailCodeApiTest extends MemberApiTestBase {

    private final Web web = new Web();

    @Test
    void 코드를_확인하면_확인_토큰을_준다() throws Exception {
        JsonNode sent = expectOk(requestCode(web, "Gachi@Example.com"));
        assertThat(sent.get("expiresInSeconds").asLong()).isEqualTo(600);
        assertThat(sent.get("resendAfterSeconds").asLong()).isEqualTo(60);
        String code = codeFromMail(EMAIL);

        JsonNode verified = expectOk(verifyCode(web, EMAIL, code));
        assertThat(verified.get("verificationToken").asString()).hasSizeGreaterThanOrEqualTo(43);
        assertThat(verified.get("expiresInSeconds").asLong()).isEqualTo(1800);
        // 확인한 코드는 다시 쓸 수 없음
        expectInvalidCode(verifyCode(web, EMAIL, code));
    }

    @Test
    void 코드와_확인_토큰은_원래_값으로_저장하지_않는다() throws Exception {
        expectOk(requestCode(web, EMAIL));
        String code = codeFromMail(EMAIL);
        assertThat(row()).doesNotContain(code);

        String token = expectOk(verifyCode(web, EMAIL, code)).get("verificationToken").asString();
        assertThat(row()).doesNotContain(token);
    }

    private String row() {
        return jdbc.sql("select code_hash, verified_token_hash::text from email_verification").query().singleRow()
                .toString();
    }

    @Test
    void 다섯_번_틀리면_맞는_코드도_쓸_수_없고_새로_받으면_된다() throws Exception {
        expectOk(requestCode(web, EMAIL));
        String code = codeFromMail(EMAIL);
        for (int i = 0; i < 5; i++) {
            expectInvalidCode(verifyCode(web, EMAIL, wrongCode(code)));
        }
        expectInvalidCode(verifyCode(web, EMAIL, code));

        time.advance(Duration.ofSeconds(60));
        verifiedToken(web, EMAIL);
    }

    @Test
    void 네_번_틀린_뒤에는_맞는_코드를_쓸_수_있다() throws Exception {
        expectOk(requestCode(web, EMAIL));
        String code = codeFromMail(EMAIL);
        for (int i = 0; i < 4; i++) {
            expectInvalidCode(verifyCode(web, EMAIL, wrongCode(code)));
        }

        expectOk(verifyCode(web, EMAIL, code));
    }

    @Test
    void 코드는_10분_동안만_쓸_수_있다() throws Exception {
        expectOk(requestCode(web, EMAIL));
        String code = codeFromMail(EMAIL);

        time.advance(Duration.ofMinutes(10));
        expectInvalidCode(verifyCode(web, EMAIL, code));

        time.advance(Duration.ofSeconds(-1));
        expectOk(verifyCode(web, EMAIL, code));
    }

    @Test
    void 새로_받으면_옛_코드와_옛_확인_토큰을_쓸_수_없다() throws Exception {
        expectOk(requestCode(web, EMAIL));
        String old = codeFromMail(EMAIL);
        time.advance(Duration.ofSeconds(60));
        expectOk(requestCode(web, EMAIL));
        String next = codeFromMail(EMAIL);
        // 백만 번에 한 번은 같은 코드가 나옴
        if (!old.equals(next)) {
            expectInvalidCode(verifyCode(web, EMAIL, old));
        }
        String oldToken = expectOk(verifyCode(web, EMAIL, next)).get("verificationToken").asString();

        time.advance(Duration.ofSeconds(60));
        expectOk(requestCode(web, EMAIL));
        expectError(signUp(web, signupForm(EMAIL, oldToken)), 422, "SIGNUP_VERIFICATION_EXPIRED");
    }

    @Test
    void 코드를_받지_않은_이메일과_잘못된_입력() throws Exception {
        expectInvalidCode(verifyCode(web, EMAIL, "123456"));
        for (String code : new String[] {"", "12345", "1234567", "12345a"}) {
            expectError(verifyCode(web, EMAIL, code), 400, "VALIDATION_FAILED");
        }
        expectError(requestCode(web, "gachi"), 400, "VALIDATION_FAILED");
        expectError(requestCode(web, ""), 400, "VALIDATION_FAILED");
        assertThat(mails.pending()).isEmpty();
    }

    @Test
    void 틀린_코드를_동시에_보내도_다섯_번만_확인한다() throws Exception {
        expectOk(requestCode(web, EMAIL));
        String wrong = wrongCode(codeFromMail(EMAIL));
        App app = new App();
        Callable<HttpResponse<String>> attempt = () -> verifyCode(app, EMAIL, wrong);

        ConcurrentRequests.together(Collections.nCopies(20, attempt)).forEach(this::expectInvalidCode);

        assertThat(jdbc.sql("select failure_count from email_verification").query(Integer.class).single())
                .isEqualTo(5);
    }

    @Test
    void 이미_가입한_이메일은_코드가_맞은_뒤에만_알린다() throws Exception {
        newMember(EMAIL);
        String free = "free@example.com";

        HttpResponse<String> taken = requestCode(web, EMAIL);
        HttpResponse<String> notTaken = requestCode(web, free);
        assertThat(taken.statusCode()).isEqualTo(notTaken.statusCode()).isEqualTo(200);
        assertThat(taken.body()).isEqualTo(notTaken.body());
        assertThat(mails.pending()).hasSize(2).extracting(mail -> mail.text().replaceAll("[0-9]{6}", ""))
                .satisfies(texts -> assertThat(List.copyOf(texts)).allMatch(texts.getFirst()::equals));

        String code = codeFromMail(EMAIL);
        expectInvalidCode(verifyCode(web, EMAIL, wrongCode(code)));
        expectError(verifyCode(web, EMAIL, code), 422, "SIGNUP_EMAIL_TAKEN");
    }

    private void expectInvalidCode(HttpResponse<String> response) {
        expectError(response, 422, "SIGNUP_CODE_INVALID");
    }
}
