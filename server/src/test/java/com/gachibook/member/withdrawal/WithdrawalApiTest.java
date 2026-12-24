package com.gachibook.member.withdrawal;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.MemberApiTestBase;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class WithdrawalApiTest extends MemberApiTestBase {

    // 기반 클래스가 고정한 2027-01-05 12:00에서 7일 뒤
    private static final String SCHEDULED = "2027-01-12T12:00:00+09:00";
    private static final String WRONG = "Wrong-pass-1";

    private final Web web = new Web();
    private final App app = new App();

    @BeforeEach
    void loggedIn() throws Exception {
        newMember(EMAIL);
        expectOk(login(web, EMAIL, PASSWORD));
        expectOk(login(app, EMAIL, PASSWORD));
    }

    // 수용 시나리오 5
    @Test
    void 탈퇴하면_모든_기기가_로그아웃되고_쿠키가_지워진다() throws Exception {
        assertThat(expectOk(web.get(ME + "/withdrawal")).get("deletionScheduledAt").asString()).isEqualTo(SCHEDULED);
        Web copied = web.copy();

        assertThat(expectOk(withdraw(web)).get("deletionScheduledAt").asString()).isEqualTo(SCHEDULED);

        assertThat(web.cookieNames()).containsExactly("XSRF-TOKEN");
        expectLoggedOut(copied);
        expectLoggedOut(app);
        assertThat(count("member_session")).isZero();
    }

    @Test
    void 앱에서도_탈퇴한다() throws Exception {
        HttpResponse<String> response = withdraw(app);

        assertThat(expectOk(response).get("deletionScheduledAt").asString()).isEqualTo(SCHEDULED);
        assertThat(response.headers().allValues("Set-Cookie")).noneMatch(cookie -> cookie.startsWith("gb_"));
        expectLoggedOut(app);
        expectLoggedOut(web);
    }

    // 수용 시나리오 6
    @Test
    void 유예_중에는_비밀번호가_맞을_때만_알리고_철회하면_되살아난다() throws Exception {
        expectOk(withdraw(web));
        time.advance(Duration.ofDays(6));

        expectError(login(web, EMAIL, WRONG), 422, "LOGIN_FAILED");
        expectPending(login(web, EMAIL, PASSWORD));
        // 알리는 응답은 실패 횟수를 바꾸지 않음
        assertThat(failures()).isEqualTo(1);
        expectError(web.me(), 401, "UNAUTHENTICATED");

        expectError(cancelWithdrawal(web, EMAIL, WRONG), 422, "LOGIN_FAILED");
        expectOk(cancelWithdrawal(web, EMAIL, PASSWORD));
        assertThat(count("login_failure")).isZero();
        var me = expectOk(web.me());
        assertThat(me.get("name").asString()).isEqualTo("김가치");
        assertThat(me.get("phone").asString()).isEqualTo("01012345678");
        expectOk(login(app, EMAIL, PASSWORD));

        // 다시 탈퇴하면 그때부터 7일
        assertThat(expectOk(withdraw(app)).get("deletionScheduledAt").asString())
                .isEqualTo("2027-01-18T12:00:00+09:00");
    }

    @Test
    void 유예가_아닌_계정의_철회는_로그인과_같다() throws Exception {
        App other = new App();

        expectOk(cancelWithdrawal(other, EMAIL, PASSWORD));

        expectOk(other.me());
        expectOk(web.me());
        expectError(cancelWithdrawal(other, "none@example.com", PASSWORD), 422, "LOGIN_FAILED");
    }

    @Test
    void 로그인과_철회에서_틀린_횟수를_함께_센다() throws Exception {
        expectOk(withdraw(web));
        for (int i = 0; i < 3; i++) {
            expectError(login(app, EMAIL, WRONG), 422, "LOGIN_FAILED");
        }
        for (int i = 0; i < 2; i++) {
            expectError(cancelWithdrawal(app, EMAIL, WRONG), 422, "LOGIN_FAILED");
        }

        expectError(cancelWithdrawal(app, EMAIL, PASSWORD), 429, "LOGIN_BLOCKED");
        expectError(login(app, EMAIL, PASSWORD), 429, "LOGIN_BLOCKED");
        assertThat(status()).isEqualTo("WITHDRAWING");
    }

    @Test
    void 유예_중에_재설정해도_상태는_그대로다() throws Exception {
        expectOk(withdraw(web));

        expectOk(confirmReset(app, resetToken(EMAIL), NEW_PASSWORD));

        assertThat(status()).isEqualTo("WITHDRAWING");
        expectPending(login(app, EMAIL, NEW_PASSWORD));
        expectOk(cancelWithdrawal(app, EMAIL, NEW_PASSWORD));
    }

    // 수용 시나리오 7
    @Test
    void 유예_중인_이메일은_코드가_맞은_뒤에_알린다() throws Exception {
        expectOk(withdraw(web));
        expectOk(requestCode(web, EMAIL));
        String code = codeFromMail(EMAIL);

        expectError(verifyCode(web, EMAIL, wrongCode(code)), 422, "SIGNUP_CODE_INVALID");
        expectError(verifyCode(web, EMAIL, code), 422, "SIGNUP_WITHDRAWAL_PENDING");
    }

    @Test
    void 로그인과_CSRF_헤더가_있어야_한다() throws Exception {
        expectError(withdraw(new App()), 401, "UNAUTHENTICATED");
        expectError(withdraw(web.copy().withoutCsrf()), 403, "CSRF_INVALID");
        assertThat(status()).isEqualTo("ACTIVE");
    }

    private void expectPending(HttpResponse<String> response) {
        assertThat(expectError(response, 422, "MEMBER_WITHDRAWAL_PENDING").at("/details/deletionScheduledAt")
                .asString()).isEqualTo(SCHEDULED);
    }

    private int failures() {
        return jdbc.sql("select failure_count from login_failure").query(Integer.class).single();
    }

    private String status() {
        return jdbc.sql("select status from member").query(String.class).single();
    }
}
