package com.gachibook.operator.account;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.support.OperatorApiTestBase;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.logging.LogLevel;
import org.springframework.boot.logging.LoggingSystem;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;

@ExtendWith(OutputCaptureExtension.class)
class OperatorSecretsTest extends OperatorApiTestBase {

    private static final String EMAIL = "a@gachibook.example";

    @Autowired
    TransactionTemplate transaction;

    @Test
    void 읽은_뒤_로그인해도_저장되고_쓴_코드는_계속_거절된다() throws Exception {
        Browser admin = superAdmin();
        Operator operator = enrolled(EMAIL, Role.OPERATIONS);
        String path = OPERATORS + "/" + idOf(EMAIL);
        long version = expectOk(admin.get(path)).get("version").asLong();

        loginAgain(operator);
        JsonNode saved = expectOk(admin.put(path,
                "{\"name\":\"새이름\",\"roles\":[\"OPERATIONS\"],\"version\":%d}".formatted(version)));

        assertThat(saved.get("lastLoginAt").asString()).isEqualTo("2026-12-24T12:00:30+09:00");
        expectUsedCodeRejected(operator);
    }

    @Test
    void 저장하는_도중에_로그인해도_쓴_코드가_되살아나지_않는다() throws Exception {
        Operator operator = enrolled(EMAIL, Role.OPERATIONS);
        long id = idOf(EMAIL);

        transaction.executeWithoutResult(tx -> {
            OperatorAccount account = accounts.findById(id).orElseThrow();
            try {
                loginAgain(operator);
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
            account.update("새이름", java.util.Set.of(Role.OPERATIONS));
        });

        assertThat(jdbc.sql("select name from operator_account where id = ?").param(id).query(String.class).single())
                .isEqualTo("새이름");
        assertThat(jdbc.sql("select last_login_at = ? from operator_account where id = ?")
                .params(time.instant().atOffset(java.time.ZoneOffset.UTC), id).query(Boolean.class).single()).isTrue();
        expectUsedCodeRejected(operator);
    }

    @Test
    void 비밀_값은_서버_로그에_남지_않는다(CapturedOutput output) throws Exception {
        LoggingSystem logging = LoggingSystem.get(getClass().getClassLoader());
        // 개발하면서 켤 수 있는 수준. 요청과 응답 본문을 문자열로 바꿔 남긴다
        logging.setLogLevel("org.springframework.web", LogLevel.DEBUG);
        try {
            Browser admin = superAdmin();
            JsonNode created = expectCreated(admin.post(OPERATORS,
                    "{\"name\":\"이름\",\"email\":\"%s\",\"roles\":[\"CONTENT\"]}".formatted(EMAIL)));
            String first = created.get("tempPassword").asString();
            Browser browser = new Browser();
            browser.expectStage(browser.login(EMAIL, first), "PASSWORD_CHANGE_REQUIRED");
            browser.expectStage(browser.changePassword(first, PASSWORD), "OTP_ENROLLMENT_REQUIRED");
            String key = browser.enroll();
            String code = code(key);
            expectError(new Browser().login(EMAIL, "Wrong-pass-1"), 422, "LOGIN_FAILED");
            expectOk(browser.refresh());
            String second = expectOk(admin.post(OPERATORS + "/" + created.get("id") + "/password-reset", ""))
                    .get("tempPassword").asString();
            time.advance(Duration.ofSeconds(30));
            Browser again = new Browser();
            again.expectStage(again.login(EMAIL, second), "OTP_REQUIRED");

            assertThat(output.getAll()).contains("TempPassword[가림]", "LoginForm[가림]");
            for (String secret : List.of(first, second, PASSWORD, TEMP_PASSWORD, "Wrong-pass-1", key,
                    "\"" + code + "\"", browser.cookie("gb_operator_access"), browser.cookie("gb_operator_refresh"),
                    again.cookie("gb_operator_access"), again.cookie("gb_operator_refresh"))) {
                // 실패했을 때 값이 보고서에 남지 않게 참·거짓으로 비교
                assertThat(output.getAll().contains(secret)).isFalse();
            }
        } finally {
            logging.setLogLevel("org.springframework.web", null);
        }
    }

    // loginAgain이 쓴 코드를 다시 넣음
    private void expectUsedCodeRejected(Operator operator) throws Exception {
        Browser browser = new Browser();
        browser.expectStage(browser.login(EMAIL, PASSWORD), "OTP_REQUIRED");
        expectError(browser.otp(code(operator.otpKey())), 422, "OPERATOR_OTP_INVALID");
    }
}
