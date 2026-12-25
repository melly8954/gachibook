package com.gachibook.operator.account;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.support.OperatorApiTestBase;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class OperatorAccountActionTest extends OperatorApiTestBase {

    private static final String EMAIL = "a@gachibook.example";
    private Browser admin;
    private Operator operator;

    @BeforeEach
    void login() throws Exception {
        admin = superAdmin();
        operator = enrolled(EMAIL, Role.OPERATIONS);
        expectOk(operator.browser().me());
    }

    @Test
    void 비활성화하면_바로_끝나고_재활성화해도_옛_로그인은_살아나지_않는다() throws Exception {
        assertThat(expectOk(act("deactivate")).get("active").asBoolean()).isFalse();
        operator.browser().expectLoggedOut();
        expectError(new Browser().login(EMAIL, PASSWORD), 422, "OPERATOR_INACTIVE");
        expectStatus(act("deactivate"), "INACTIVE");

        assertThat(expectOk(act("activate")).get("active").asBoolean()).isTrue();
        operator.browser().expectLoggedOut();
        expectStatus(act("activate"), "ACTIVE");
        loginAgain(operator);
    }

    @Test
    void 비밀번호를_초기화하면_임시_비밀번호로_다시_시작한다() throws Exception {
        JsonNode reset = expectOk(act("password-reset"));
        String tempPassword = reset.get("tempPassword").asString();
        assertThat(reset.get("id").asLong()).isEqualTo(idOf(EMAIL));
        assertThat(reset.get("tempPasswordExpiresAt").asString()).isEqualTo("2026-12-25T12:00:00+09:00");
        operator.browser().expectLoggedOut();
        expectError(new Browser().login(EMAIL, PASSWORD), 422, "LOGIN_FAILED");

        time.advance(Duration.ofSeconds(30));
        Browser browser = new Browser();
        browser.expectStage(browser.login(EMAIL, tempPassword), "OTP_REQUIRED");
        browser.expectStage(browser.otp(code(operator.otpKey())), "PASSWORD_CHANGE_REQUIRED");
        browser.expectStage(browser.changePassword(tempPassword, "Other-pass-1"), "ACTIVE");
    }

    @Test
    void 다시_초기화하면_앞의_임시_비밀번호는_쓸_수_없다() throws Exception {
        String first = expectOk(act("password-reset")).get("tempPassword").asString();
        String second = expectOk(act("password-reset")).get("tempPassword").asString();

        expectError(new Browser().login(EMAIL, first), 422, "LOGIN_FAILED");
        expectOk(new Browser().login(EMAIL, second));
    }

    @Test
    void OTP를_초기화하면_다시_등록해야_한다() throws Exception {
        assertThat(expectOk(act("otp-reset")).get("otpEnrolled").asBoolean()).isFalse();
        operator.browser().expectLoggedOut();
        expectStatus(act("otp-reset"), "OTP_NOT_ENROLLED");

        Browser browser = new Browser();
        browser.expectStage(browser.login(EMAIL, PASSWORD), "OTP_ENROLLMENT_REQUIRED");
        assertThat(browser.enroll()).isNotEqualTo(operator.otpKey());
        expectOk(browser.me());
    }

    @Test
    void 비활성_계정도_초기화할_수_있지만_재활성화해야_로그인한다() throws Exception {
        expectOk(act("deactivate"));
        assertThat(expectOk(act("otp-reset")).get("active").asBoolean()).isFalse();
        String tempPassword = expectOk(act("password-reset")).get("tempPassword").asString();
        expectError(new Browser().login(EMAIL, tempPassword), 422, "OPERATOR_INACTIVE");

        expectOk(act("activate"));
        Browser browser = new Browser();
        browser.expectStage(browser.login(EMAIL, tempPassword), "PASSWORD_CHANGE_REQUIRED");
    }

    @Test
    void 처리하면_먼저_연_수정_화면의_저장은_거절한다() throws Exception {
        String path = OPERATORS + "/" + idOf(EMAIL);
        long version = expectOk(admin.get(path)).get("version").asLong();
        long after = expectOk(act("deactivate")).get("version").asLong();
        String body = "{\"name\":\"이름\",\"roles\":[\"OPERATIONS\"],\"version\":%d}";

        expectError(admin.put(path, body.formatted(version)), 409, "CONFLICT_MODIFIED");
        expectOk(admin.put(path, body.formatted(after)));
    }

    private HttpResponse<String> act(String action) throws Exception {
        return admin.post(OPERATORS + "/" + idOf(EMAIL) + "/" + action, "");
    }

    private void expectStatus(HttpResponse<String> response, String status) {
        assertThat(expectError(response, 409, "ALREADY_PROCESSED").at("/details/currentStatus").asString())
                .isEqualTo(status);
    }
}
