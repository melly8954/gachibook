package com.gachibook.audit.access;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.support.AuditLogs;
import com.gachibook.support.AuditLogs.AccessLog;
import com.gachibook.support.OperatorApiTestBase;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 관리자 콘솔의 로그인 기록 (012 FR-003, FR-006, research R10) */
class LoginLogTest extends OperatorApiTestBase {

    private static final String EMAIL = "a@gachibook.example";
    private static final String WRONG = "Wrong-pass-1";

    private AuditLogs logs;

    // 이메일로 찾으므로 다른 테스트의 로그인을 비움
    @BeforeEach
    void clearLogs() {
        logs = new AuditLogs(jdbc);
        logs.clear();
    }

    @Test
    void 성공은_로그인을_마칠_때_하나만_남는다() throws Exception {
        newAccount(EMAIL, Role.CONTENT);
        Browser browser = new Browser();
        browser.expectStage(browser.login(EMAIL, TEMP_PASSWORD), "PASSWORD_CHANGE_REQUIRED");
        // 비밀번호를 바꾸는 확인은 로그인 확인이 아님
        assertThat(browser.changePassword(WRONG, PASSWORD).statusCode()).isEqualTo(400);
        browser.expectStage(browser.changePassword(TEMP_PASSWORD, PASSWORD), "OTP_ENROLLMENT_REQUIRED");
        assertThat(logs.loginsOf(EMAIL)).isEmpty();
        String key = browser.enroll();
        expectKinds("LOGIN_SUCCESS");

        time.advance(Duration.ofSeconds(30));
        Browser next = new Browser();
        next.expectStage(next.login(EMAIL, PASSWORD), "OTP_REQUIRED");
        next.expectStage(next.otp(code(key)), "ACTIVE");
        expectOk(next.refresh());

        expectKinds("LOGIN_SUCCESS", "LOGIN_SUCCESS");
        AccessLog log = logs.loginsOf(EMAIL).getFirst();
        assertThat(log.actorType()).isEqualTo("OPERATOR");
        assertThat(log.operatorId()).isEqualTo(idOf(EMAIL));
        assertThat(log.operatorName()).isEqualTo("김운영");
        assertThat(log.operatorEmail()).isEqualTo(EMAIL);
        assertThat(log.screen()).isNull();
        assertThat(log.clientAddress()).isIn("127.0.0.1", "0:0:0:0:0:0:0:1");
        assertThat(log.createdAt()).isEqualTo(time.instant().minusSeconds(30));
    }

    @Test
    void 비밀번호가_거절될_때마다_남는다() throws Exception {
        newAccount(EMAIL, Role.CONTENT);
        Browser browser = new Browser();
        expectError(browser.login(" A@Gachibook.example ".strip(), WRONG), 422, "LOGIN_FAILED");
        expectError(browser.login("none@gachibook.example", WRONG), 422, "LOGIN_FAILED");
        for (int i = 0; i < 4; i++) {
            expectError(browser.login(EMAIL, WRONG), 422, "LOGIN_FAILED");
        }
        expectError(browser.login(EMAIL, TEMP_PASSWORD), 429, "LOGIN_BLOCKED");

        List<AccessLog> found = logs.loginsOf(EMAIL);
        assertThat(found).hasSize(6).extracting(AccessLog::kind).containsOnly("LOGIN_FAILURE");
        assertThat(found).extracting(AccessLog::operatorId).containsOnly(idOf(EMAIL));
        assertThat(found).extracting(AccessLog::operatorName).containsOnlyNulls();
        assertThat(logs.loginsOf("none@gachibook.example")).hasSize(1).first().extracting(AccessLog::operatorId)
                .isNull();
        assertThat(jdbc.sql("select string_agg(a::text, ' ') from access_log a").query(String.class).single())
                .doesNotContain(WRONG, TEMP_PASSWORD);
    }

    @Test
    void 비활성과_만료도_실패로_남는다() throws Exception {
        newAccount(EMAIL, Role.CONTENT);
        time.advance(Duration.ofHours(24));
        expectError(new Browser().login(EMAIL, TEMP_PASSWORD), 422, "OPERATOR_TEMP_PASSWORD_EXPIRED");
        jdbc.sql("update operator_account set active = false").update();
        expectError(new Browser().login(EMAIL, TEMP_PASSWORD), 422, "OPERATOR_INACTIVE");

        expectKinds("LOGIN_FAILURE", "LOGIN_FAILURE");
    }

    @Test
    void 틀린_코드는_등록할_때와_확인할_때_모두_남는다() throws Exception {
        newAccount(EMAIL, Role.CONTENT);
        Browser browser = new Browser();
        browser.login(EMAIL, TEMP_PASSWORD);
        browser.changePassword(TEMP_PASSWORD, PASSWORD);
        String key = expectOk(browser.startEnrollment()).get("manualKey").asString();
        expectError(browser.confirmEnrollment(wrongCode(key)), 422, "OPERATOR_OTP_INVALID");
        browser.expectStage(browser.confirmEnrollment(code(key)), "ACTIVE");
        time.advance(Duration.ofSeconds(30));
        Browser next = new Browser();
        next.expectStage(next.login(EMAIL, PASSWORD), "OTP_REQUIRED");
        expectError(next.otp(wrongCode(key)), 422, "OPERATOR_OTP_INVALID");

        expectKinds("LOGIN_FAILURE", "LOGIN_SUCCESS", "LOGIN_FAILURE");
        assertThat(logs.loginsOf(EMAIL)).extracting(AccessLog::operatorId).containsOnly(idOf(EMAIL));
    }

    @Test
    void 확인하지_않은_요청은_남지_않는다() throws Exception {
        Operator operator = enrolled(EMAIL, Role.CONTENT);
        logs.clear();
        expectError(new Browser().login("형식이 아님", WRONG), 400, "VALIDATION_FAILED");
        expectError(new Browser().otp("000000"), 401, "UNAUTHENTICATED");
        // 이미 마친 로그인
        operator.browser().expectWrongStage(operator.browser().otp("000000"), "ACTIVE");

        assertThat(jdbc.sql("select count(*) from access_log").query(Integer.class).single()).isZero();
    }

    @Test
    void 성공을_기록하지_못하면_로그인되지_않고_같은_코드로_다시_할_수_있다() throws Exception {
        Operator operator = enrolled(EMAIL, Role.CONTENT);
        time.advance(Duration.ofSeconds(30));
        Browser browser = new Browser();
        browser.expectStage(browser.login(EMAIL, PASSWORD), "OTP_REQUIRED");
        String code = code(operator.otpKey());

        logs.whileFailing("access_log", () -> expectError(browser.otp(code), 500, "TEMPORARY_ERROR"));

        browser.expectStage(browser.session(), "OTP_REQUIRED");
        expectError(browser.me(), 401, "UNAUTHENTICATED");
        browser.expectStage(browser.otp(code), "ACTIVE");
    }

    @Test
    void 실패를_기록하지_못해도_실패_횟수는_남는다() throws Exception {
        newAccount(EMAIL, Role.CONTENT);
        logs.whileFailing("access_log", () -> {
            for (int i = 0; i < 5; i++) {
                expectError(new Browser().login(EMAIL, WRONG), 500, "TEMPORARY_ERROR");
            }
        });

        expectError(new Browser().login(EMAIL, TEMP_PASSWORD), 429, "LOGIN_BLOCKED");
    }

    private void expectKinds(String... kinds) {
        assertThat(logs.loginsOf(EMAIL)).extracting(AccessLog::kind).containsExactly(kinds);
    }
}
