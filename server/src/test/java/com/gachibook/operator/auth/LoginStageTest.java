package com.gachibook.operator.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.support.OperatorApiTestBase;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class LoginStageTest extends OperatorApiTestBase {

    private static final String EMAIL = "a@gachibook.example";

    @Test
    void 새_계정은_비밀번호를_바꾸고_OTP를_등록해야_쓸_수_있다() throws Exception {
        long id = newAccount(EMAIL, Role.OPERATIONS).getId();
        Browser browser = new Browser();

        browser.expectStage(browser.login(EMAIL.toUpperCase(), TEMP_PASSWORD), "PASSWORD_CHANGE_REQUIRED");
        expectError(browser.me(), 401, "UNAUTHENTICATED");
        browser.expectWrongStage(browser.otp("123456"), "PASSWORD_CHANGE_REQUIRED");
        browser.expectWrongStage(browser.startEnrollment(), "PASSWORD_CHANGE_REQUIRED");
        browser.expectWrongStage(browser.confirmEnrollment("123456"), "PASSWORD_CHANGE_REQUIRED");

        browser.expectStage(browser.changePassword(TEMP_PASSWORD, PASSWORD), "OTP_ENROLLMENT_REQUIRED");
        browser.expectStage(browser.session(), "OTP_ENROLLMENT_REQUIRED");
        expectError(browser.me(), 401, "UNAUTHENTICATED");
        browser.expectWrongStage(browser.changePassword(PASSWORD, "Other-pass-1"), "OTP_ENROLLMENT_REQUIRED");
        assertThat(lastLogin(id)).isFalse();

        browser.enroll();
        expectOk(browser.me());
        assertThat(lastLogin(id)).isTrue();
        browser.expectWrongStage(browser.startEnrollment(), "ACTIVE");
    }

    @Test
    void 비밀번호만_초기화되면_OTP_확인_뒤_비밀번호를_바꾼다() throws Exception {
        Operator operator = enrolled(EMAIL, Role.OPERATIONS);
        resetPassword();
        time.advance(Duration.ofSeconds(30));
        Browser browser = new Browser();

        browser.expectStage(browser.login(EMAIL, TEMP_PASSWORD), "OTP_REQUIRED");
        expectError(browser.me(), 401, "UNAUTHENTICATED");
        browser.expectWrongStage(browser.changePassword(TEMP_PASSWORD, PASSWORD), "OTP_REQUIRED");
        browser.expectStage(browser.otp(code(operator.otpKey())), "PASSWORD_CHANGE_REQUIRED");
        expectError(browser.me(), 401, "UNAUTHENTICATED");
        browser.expectStage(browser.changePassword(TEMP_PASSWORD, PASSWORD), "ACTIVE");
        expectOk(browser.me());
    }

    @Test
    void OTP만_초기화되면_다시_등록한다() throws Exception {
        enrolled(EMAIL, Role.OPERATIONS);
        resetOtp();
        Browser browser = new Browser();

        browser.expectStage(browser.login(EMAIL, PASSWORD), "OTP_ENROLLMENT_REQUIRED");
        expectError(browser.me(), 401, "UNAUTHENTICATED");
        browser.enroll();
        expectOk(browser.me());
    }

    @Test
    void 둘_다_초기화되면_새_계정과_같다() throws Exception {
        enrolled(EMAIL, Role.OPERATIONS);
        resetPassword();
        resetOtp();
        Browser browser = new Browser();

        browser.expectStage(browser.login(EMAIL, TEMP_PASSWORD), "PASSWORD_CHANGE_REQUIRED");
        browser.expectStage(browser.changePassword(TEMP_PASSWORD, PASSWORD), "OTP_ENROLLMENT_REQUIRED");
        browser.enroll();
    }

    @Test
    void OTP_입력_단계는_5분_뒤_끝난다() throws Exception {
        Operator operator = enrolled(EMAIL, Role.OPERATIONS);
        Browser browser = new Browser();
        browser.expectStage(browser.login(EMAIL, PASSWORD), "OTP_REQUIRED");

        time.advance(Duration.ofMinutes(5).minusSeconds(1));
        browser.expectStage(browser.session(), "OTP_REQUIRED");
        time.advance(Duration.ofSeconds(1));
        expectError(browser.otp(code(operator.otpKey())), 401, "UNAUTHENTICATED");
    }

    @Test
    void 비밀번호만_맞혀서는_실패_횟수가_지워지지_않는다() throws Exception {
        Operator operator = enrolled(EMAIL, Role.OPERATIONS);
        time.advance(Duration.ofSeconds(30));
        Browser browser = new Browser();
        expectError(browser.login(EMAIL, "Wrong-pass-1"), 422, "LOGIN_FAILED");
        browser.expectStage(browser.login(EMAIL, PASSWORD), "OTP_REQUIRED");
        assertThat(failures()).isEqualTo(1);

        browser.expectStage(browser.otp(code(operator.otpKey())), "ACTIVE");
        assertThat(failures()).isZero();
    }

    @Test
    void 임시_비밀번호를_그대로_다시_쓸_수_없고_규칙도_지켜야_한다() throws Exception {
        newAccount(EMAIL, Role.OPERATIONS);
        Browser browser = new Browser();
        browser.login(EMAIL, TEMP_PASSWORD);

        assertThat(field(browser.changePassword(TEMP_PASSWORD, TEMP_PASSWORD))).isEqualTo("newPassword");
        assertThat(field(browser.changePassword(TEMP_PASSWORD, "short1!"))).isEqualTo("newPassword");
        assertThat(field(browser.changePassword("Wrong-pass-1", PASSWORD))).isEqualTo("currentPassword");
        browser.expectStage(browser.session(), "PASSWORD_CHANGE_REQUIRED");
    }

    @Test
    void 등록을_다시_시작하면_앞의_키는_쓸_수_없다() throws Exception {
        newAccount(EMAIL, Role.OPERATIONS);
        Browser browser = new Browser();
        browser.login(EMAIL, TEMP_PASSWORD);
        browser.changePassword(TEMP_PASSWORD, PASSWORD);

        expectError(browser.confirmEnrollment("123456"), 422, "OPERATOR_OTP_INVALID");
        JsonNode first = expectOk(browser.startEnrollment());
        JsonNode second = expectOk(browser.startEnrollment());
        String oldKey = first.get("manualKey").asString();
        String key = second.get("manualKey").asString();
        assertThat(key).isNotEqualTo(oldKey).matches("[A-Z2-7]{32}");
        assertThat(second.get("otpauthUri").asString())
                .isEqualTo("otpauth://totp/GachiBook:a%40gachibook.example?secret=" + key
                        + "&issuer=GachiBook&algorithm=SHA1&digits=6&period=30");
        expectError(browser.confirmEnrollment(wrongCode(key)), 422, "OPERATOR_OTP_INVALID");
        browser.expectStage(browser.confirmEnrollment(code(key)), "ACTIVE");
    }

    private String field(java.net.http.HttpResponse<String> response) {
        return expectError(response, 400, "VALIDATION_FAILED").at("/fieldErrors/0/field").asString();
    }

    private int failures() {
        return jdbc.sql("select coalesce(sum(failure_count), 0) from login_failure").query(Integer.class).single();
    }

    private boolean lastLogin(long id) {
        return jdbc.sql("select last_login_at is not null from operator_account where id = ?").param(id)
                .query(Boolean.class).single();
    }

    private void resetPassword() {
        jdbc.sql("""
                update operator_account set password_hash = ?, password_change_required = true,
                    temp_password_expires_at = ?, session_epoch = session_epoch + 1""")
                .params(passwords.encode(TEMP_PASSWORD), time.instant().plus(Duration.ofHours(24))
                        .atOffset(java.time.ZoneOffset.UTC)).update();
    }

    private void resetOtp() {
        jdbc.sql("""
                update operator_account set otp_secret = null, otp_last_used_step = null,
                    session_epoch = session_epoch + 1""").update();
    }
}
