package com.gachibook.operator.auth;

import com.gachibook.common.security.Role;
import com.gachibook.support.OperatorApiTestBase;
import org.junit.jupiter.api.Test;

class SessionRevocationTest extends OperatorApiTestBase {

    private static final String EMAIL = "a@gachibook.example";

    @Test
    void 비활성화하면_바로_끝나고_다시_활성화해도_살아나지_않는다() throws Exception {
        Browser browser = enrolled(EMAIL, Role.OPERATIONS).browser();
        jdbc.sql("update operator_account set active = false, session_epoch = session_epoch + 1").update();
        browser.expectLoggedOut();
        jdbc.sql("update operator_account set active = true").update();
        browser.expectLoggedOut();
    }

    @Test
    void 초기화로_세대_번호가_오르면_바로_끝난다() throws Exception {
        Browser browser = enrolled(EMAIL, Role.OPERATIONS).browser();
        jdbc.sql("update operator_account set session_epoch = session_epoch + 1").update();
        browser.expectLoggedOut();
    }

    @Test
    void 로그인_단계에서도_바로_끝난다() throws Exception {
        newAccount(EMAIL, Role.OPERATIONS);
        Browser browser = new Browser();
        browser.login(EMAIL, TEMP_PASSWORD);
        jdbc.sql("update operator_account set session_epoch = session_epoch + 1").update();
        expectError(browser.changePassword(TEMP_PASSWORD, PASSWORD), 401, "UNAUTHENTICATED");
    }

    @Test
    void 역할_변경은_로그인을_끊지_않고_다음_요청부터_적용된다() throws Exception {
        Browser browser = enrolled(EMAIL, Role.OPERATIONS, Role.CONTENT).browser();
        expectOk(browser.get("/api/admin/probe/cms"));
        jdbc.sql("update operator_account set role_content = false").update();
        expectError(browser.get("/api/admin/probe/cms"), 403, "FORBIDDEN");
        expectOk(browser.get("/api/admin/probe/backoffice"));
    }

    @Test
    void 비밀번호를_바꾸면_다른_곳의_로그인만_끝난다() throws Exception {
        Operator operator = enrolled(EMAIL, Role.OPERATIONS);
        Browser other = loginAgain(operator);

        expectError(operator.browser().changeMyPassword(PASSWORD, "weak"), 400, "VALIDATION_FAILED");
        expectOk(other.me());
        expectOk(operator.browser().changeMyPassword(PASSWORD, "Other-pass-1"));
        expectOk(operator.browser().me());
        operator.browser().expectStage(operator.browser().refresh(), "ACTIVE");
        other.expectLoggedOut();

        expectError(new Browser().login(EMAIL, PASSWORD), 422, "LOGIN_FAILED");
        Browser again = new Browser();
        again.expectStage(again.login(EMAIL, "Other-pass-1"), "OTP_REQUIRED");
    }
}
