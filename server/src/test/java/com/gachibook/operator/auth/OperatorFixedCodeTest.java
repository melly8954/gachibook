package com.gachibook.operator.auth;

import com.gachibook.common.security.Role;
import com.gachibook.support.OperatorApiTestBase;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

/** 개발 PC의 고정 코드로 관리자 로그인 (001 research R16, 002 research R7) */
@TestPropertySource(properties = "gachibook.login.fixed-code=000000")
class OperatorFixedCodeTest extends OperatorApiTestBase {

    private static final String EMAIL = "a@gachibook.example";
    private static final String FIXED = "000000";

    @Test
    void 고정_코드로_등록하고_몇_번이든_로그인한다() throws Exception {
        newAccount(EMAIL, Role.OPERATIONS);
        Browser first = new Browser();
        first.expectStage(first.login(EMAIL, TEMP_PASSWORD), "PASSWORD_CHANGE_REQUIRED");
        first.expectStage(first.changePassword(TEMP_PASSWORD, PASSWORD), "OTP_ENROLLMENT_REQUIRED");
        // 등록을 시작하지 않으면 옮길 비밀 값이 없음
        expectError(first.confirmEnrollment(FIXED), 422, "OPERATOR_OTP_INVALID");
        String key = expectOk(first.startEnrollment()).get("manualKey").asString();
        first.expectStage(first.confirmEnrollment(FIXED), "ACTIVE");

        for (int i = 0; i < 2; i++) {
            Browser again = new Browser();
            again.expectStage(again.login(EMAIL, PASSWORD), "OTP_REQUIRED");
            again.expectStage(again.otp(FIXED), "ACTIVE");
        }

        // 인증 앱의 코드도 그대로 받음
        Browser app = new Browser();
        app.expectStage(app.login(EMAIL, PASSWORD), "OTP_REQUIRED");
        app.expectStage(app.otp(code(key)), "ACTIVE");
    }

    @Test
    void 비밀번호가_틀리거나_다른_코드면_로그인할_수_없다() throws Exception {
        Operator operator = enrolled(EMAIL, Role.OPERATIONS);
        time.advance(Duration.ofSeconds(30));
        Browser browser = new Browser();

        expectError(browser.login(EMAIL, "Wrong-pass-1"), 422, "LOGIN_FAILED");
        browser.expectStage(browser.login(EMAIL, PASSWORD), "OTP_REQUIRED");
        String wrong = code(operator.otpKey(), Duration.ofMinutes(10));
        expectError(browser.otp(wrong), 422, "OPERATOR_OTP_INVALID");
        browser.expectStage(browser.otp(FIXED), "ACTIVE");
    }
}
