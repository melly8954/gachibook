package com.gachibook.operator.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import com.gachibook.common.security.Role;
import com.gachibook.operator.account.OperatorAccount;
import com.gachibook.support.OperatorApiTestBase;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.transaction.support.TransactionTemplate;

@ExtendWith(OutputCaptureExtension.class)
class BootstrapAdminTest extends OperatorApiTestBase {

    private static final String EMAIL = "root@gachibook.example";
    private static final String NEXT = "Next-pass-789";

    @Autowired
    TransactionTemplate transaction;

    @Test
    void 운영자가_없으면_최고_관리자를_만들고_로그인할_수_있다(CapturedOutput output) throws Exception {
        start(EMAIL, TEMP_PASSWORD);

        OperatorAccount account = accounts.findByEmail(EMAIL).orElseThrow();
        assertThat(account.getRoles()).containsExactly(Role.SUPER_ADMIN);
        assertThat(output).doesNotContain(TEMP_PASSWORD).doesNotContain(EMAIL);
        Browser browser = new Browser();
        browser.expectStage(browser.login(EMAIL, TEMP_PASSWORD), "PASSWORD_CHANGE_REQUIRED");
        browser.expectStage(browser.changePassword(TEMP_PASSWORD, PASSWORD), "OTP_ENROLLMENT_REQUIRED");
        browser.enroll();
        expectOk(browser.me());
    }

    @Test
    void 다른_운영자가_있으면_만들지_않는다() {
        newAccount("a@gachibook.example", Role.CONTENT);
        start(EMAIL, TEMP_PASSWORD);

        assertThat(accounts.count()).isEqualTo(1);
    }

    @Test
    void 기한이_지난_최초_계정은_임시_비밀번호를_새로_적는다() throws Exception {
        start(EMAIL, TEMP_PASSWORD);
        Browser old = new Browser();
        time.advance(Duration.ofHours(24).minusSeconds(1));
        old.login(EMAIL, TEMP_PASSWORD);
        start(EMAIL, NEXT);
        expectError(new Browser().login(EMAIL, NEXT), 422, "LOGIN_FAILED");

        time.advance(Duration.ofSeconds(1));
        start(EMAIL.toUpperCase(), NEXT);
        assertThat(accounts.findAll()).singleElement().extracting(OperatorAccount::getSessionEpoch).isEqualTo(1);
        expectError(old.session(), 401, "UNAUTHENTICATED");
        Browser browser = new Browser();
        browser.expectStage(browser.login(EMAIL, NEXT), "PASSWORD_CHANGE_REQUIRED");
    }

    @Test
    void 비밀번호를_바꾼_계정은_그대로_둔다() throws Exception {
        start(EMAIL, TEMP_PASSWORD);
        Browser browser = new Browser();
        browser.login(EMAIL, TEMP_PASSWORD);
        browser.changePassword(TEMP_PASSWORD, PASSWORD);

        time.advance(Duration.ofDays(2));
        start(EMAIL, NEXT);
        expectError(new Browser().login(EMAIL, NEXT), 422, "LOGIN_FAILED");
        expectOk(new Browser().login(EMAIL, PASSWORD));
    }

    @Test
    void 이메일이_다르면_건드리지_않고_이유만_남긴다(CapturedOutput output) throws Exception {
        start(EMAIL, TEMP_PASSWORD);
        time.advance(Duration.ofDays(2));
        start("other@gachibook.example", NEXT);

        assertThat(accounts.count()).isEqualTo(1);
        expectError(new Browser().login(EMAIL, NEXT), 422, "LOGIN_FAILED");
        assertThat(output).contains("BOOTSTRAP_ADMIN_EMAIL").doesNotContain(EMAIL)
                .doesNotContain("other@gachibook.example").doesNotContain(NEXT);
    }

    @ParameterizedTest
    @CsvSource({"'',Temp-pass-123", "root@gachibook.example,''"})
    void 값이_없으면_아무것도_하지_않는다(String email, String password) {
        start(email, password);

        assertThat(accounts.count()).isZero();
    }

    @ParameterizedTest
    @CsvSource({"root@gachibook.example,weakpass,BOOTSTRAP_ADMIN_PASSWORD",
            "형식이아님,Temp-pass-123,BOOTSTRAP_ADMIN_EMAIL"})
    void 규칙에_맞지_않는_값이면_이유를_알리고_값은_보이지_않는다(String email, String password, String name) {
        assertThatIllegalStateException().isThrownBy(() -> start(email, password))
                .withMessageContaining(name)
                .satisfies(e -> assertThat(e.getMessage()).doesNotContain(email).doesNotContain(password));
        assertThat(accounts.count()).isZero();
    }

    /** 서버를 띄울 때와 같은 처리 */
    private void start(String email, String password) {
        new BootstrapAdminRunner(new BootstrapAdminProperties(email, "최고관리자", password), accounts, passwords, time,
                transaction).run(null);
    }
}
