package com.gachibook.operator.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.support.OperatorApiTestBase;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class LoginFailureTest extends OperatorApiTestBase {

    private static final String EMAIL = "a@gachibook.example";
    private static final String WRONG = "Wrong-pass-1";

    @Test
    void 없는_이메일과_틀린_비밀번호의_응답이_같고_똑같이_막힌다() throws Exception {
        newAccount(EMAIL, Role.CONTENT);
        Browser browser = new Browser();
        for (int i = 0; i < 5; i++) {
            JsonNode known = expectError(browser.login(EMAIL, WRONG), 422, "LOGIN_FAILED");
            JsonNode unknown = expectError(browser.login("none@gachibook.example", WRONG), 422, "LOGIN_FAILED");
            assertThat(known.get("message")).isEqualTo(unknown.get("message"));
            assertThat(known.get("details")).isEqualTo(unknown.get("details"));
        }
        expectError(browser.login(EMAIL, TEMP_PASSWORD), 429, "LOGIN_BLOCKED");
        expectError(browser.login("none@gachibook.example", WRONG), 429, "LOGIN_BLOCKED");
    }

    @Test
    void 비밀번호와_OTP의_실패를_함께_세고_10분_뒤_풀린다() throws Exception {
        Operator operator = enrolled(EMAIL, Role.CONTENT);
        time.advance(Duration.ofSeconds(30));
        Browser browser = new Browser();
        for (int i = 0; i < 3; i++) {
            expectError(browser.login(EMAIL, WRONG), 422, "LOGIN_FAILED");
        }
        browser.expectStage(browser.login(EMAIL, PASSWORD), "OTP_REQUIRED");
        for (int i = 0; i < 2; i++) {
            expectError(browser.otp(wrongCode(operator.otpKey())), 422, "OPERATOR_OTP_INVALID");
        }

        JsonNode blocked = expectError(browser.otp(code(operator.otpKey())), 429, "LOGIN_BLOCKED");
        assertThat(blocked.at("/details/retryAfterSeconds").asLong()).isEqualTo(600);
        expectError(new Browser().login(EMAIL, PASSWORD), 429, "LOGIN_BLOCKED");

        time.advance(Duration.ofMinutes(10));
        loginAgain(operator);
    }

    @Test
    void 틀린_코드를_동시에_보내도_다섯_번만_확인한다() throws Exception {
        Operator operator = enrolled(EMAIL, Role.CONTENT);
        Browser browser = new Browser();
        browser.expectStage(browser.login(EMAIL, PASSWORD), "OTP_REQUIRED");
        String wrong = wrongCode(operator.otpKey());

        assertThat(statuses(20, () -> browser.copy().otp(wrong))).containsOnly(422, 429)
                .filteredOn(status -> status == 422).hasSize(5);
    }

    @Test
    void 같은_코드를_동시에_보내도_한_번만_통한다() throws Exception {
        Operator operator = enrolled(EMAIL, Role.CONTENT);
        time.advance(Duration.ofSeconds(30));
        List<Browser> browsers = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            Browser browser = new Browser();
            browser.expectStage(browser.login(EMAIL, PASSWORD), "OTP_REQUIRED");
            browsers.add(browser);
        }
        String code = code(operator.otpKey());
        var next = Collections.synchronizedList(new ArrayList<>(browsers));

        assertThat(statuses(4, () -> next.removeFirst().otp(code))).filteredOn(status -> status == 200).hasSize(1);
    }

    @Test
    void 비활성은_비밀번호가_맞을_때만_알리고_실패로_세지_않는다() throws Exception {
        newAccount(EMAIL, Role.CONTENT);
        jdbc.sql("update operator_account set active = false").update();
        Browser browser = new Browser();

        expectError(browser.login(EMAIL, WRONG), 422, "LOGIN_FAILED");
        for (int i = 0; i < 5; i++) {
            expectError(browser.login(EMAIL, TEMP_PASSWORD), 422, "OPERATOR_INACTIVE");
        }
    }

    @Test
    void 임시_비밀번호는_24시간까지만_쓸_수_있다() throws Exception {
        newAccount(EMAIL, Role.CONTENT);
        Browser browser = new Browser();

        time.advance(Duration.ofHours(24).minusSeconds(1));
        browser.expectStage(browser.login(EMAIL, TEMP_PASSWORD), "PASSWORD_CHANGE_REQUIRED");
        time.advance(Duration.ofSeconds(1));
        expectError(browser.login(EMAIL, TEMP_PASSWORD), 422, "OPERATOR_TEMP_PASSWORD_EXPIRED");
        expectError(browser.login(EMAIL, WRONG), 422, "LOGIN_FAILED");
    }

    @Test
    void 내_계정에서_현재_비밀번호를_틀려도_센다() throws Exception {
        Browser browser = enrolled(EMAIL, Role.CONTENT).browser();
        for (int i = 0; i < 5; i++) {
            assertThat(expectError(browser.changeMyPassword(WRONG, "Other-pass-1"), 400, "VALIDATION_FAILED")
                    .at("/fieldErrors/0/field").asString()).isEqualTo("currentPassword");
        }
        expectError(browser.changeMyPassword(PASSWORD, "Other-pass-1"), 429, "LOGIN_BLOCKED");
        expectOk(browser.me());
    }

    @Test
    void 입력이_비었거나_형식이_다르면_400이고_세지_않는다() throws Exception {
        Browser browser = new Browser();
        expectError(browser.login("", ""), 400, "VALIDATION_FAILED");
        expectError(browser.login("형식이 아님", WRONG), 400, "VALIDATION_FAILED");
        expectError(browser.login("a@" + "b".repeat(260), WRONG), 400, "VALIDATION_FAILED");
        assertThat(jdbc.sql("select count(*) from login_failure").query(Integer.class).single()).isZero();
    }

    private static List<Integer> statuses(int times, Callable<HttpResponse<String>> request) throws Exception {
        try (var threads = Executors.newFixedThreadPool(times)) {
            List<Integer> statuses = new ArrayList<>();
            for (var result : threads.invokeAll(Collections.nCopies(times, request))) {
                statuses.add(result.get().statusCode());
            }
            return statuses;
        }
    }
}
