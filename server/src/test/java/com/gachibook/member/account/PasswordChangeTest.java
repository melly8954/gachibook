package com.gachibook.member.account;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.ConcurrentRequests;
import com.gachibook.support.MemberApiTestBase;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

class PasswordChangeTest extends MemberApiTestBase {

    private static final String WRONG = "Wrong-pass-1";

    private final Web web = new Web();
    private final App app = new App();

    @BeforeEach
    void loggedIn() throws Exception {
        newMember(EMAIL);
        expectOk(login(web, EMAIL, PASSWORD));
        expectOk(login(app, EMAIL, PASSWORD));
    }

    // 수용 시나리오 3, SC-002
    @Test
    void 바꾼_기기만_남고_다른_기기는_로그아웃된다() throws Exception {
        expectOk(changePassword(web, PASSWORD, NEW_PASSWORD));

        expectOk(web.me());
        expectOk(web.refresh());
        expectLoggedOut(app);
        assertThat(count("member_session")).isEqualTo(1);
        expectError(login(app, EMAIL, PASSWORD), 422, "LOGIN_FAILED");
        expectOk(login(app, EMAIL, NEW_PASSWORD));
    }

    @Test
    void 틀린_현재_비밀번호는_로그인_실패와_함께_센다() throws Exception {
        for (int i = 0; i < 3; i++) {
            expectError(login(new App(), EMAIL, WRONG), 422, "LOGIN_FAILED");
        }
        for (int i = 0; i < 2; i++) {
            assertThat(expectError(changePassword(web, WRONG, NEW_PASSWORD), 400, "VALIDATION_FAILED")
                    .at("/fieldErrors/0/field").asString()).isEqualTo("currentPassword");
        }

        expectError(changePassword(web, PASSWORD, NEW_PASSWORD), 429, "LOGIN_BLOCKED");
        expectOk(web.me());
        expectOk(app.me());
    }

    @Test
    void 바꾸면_실패를_0부터_다시_센다() throws Exception {
        for (int i = 0; i < 4; i++) {
            expectError(changePassword(web, WRONG, NEW_PASSWORD), 400, "VALIDATION_FAILED");
        }

        expectOk(changePassword(web, PASSWORD, NEW_PASSWORD));

        assertThat(count("login_failure")).isZero();
    }

    @Test
    void 규칙에_맞지_않는_새_비밀번호는_실패로_세지_않는다() throws Exception {
        assertThat(expectError(changePassword(web, WRONG, "short"), 400, "VALIDATION_FAILED")
                .at("/fieldErrors/0/field").asString()).isEqualTo("newPassword");
        assertThat(count("login_failure")).isZero();
    }

    @Test
    void 옛_비밀번호를_확인한_뒤_바뀌면_그_로그인은_쓸_수_없다() throws Exception {
        App late = new App();
        // 로그인이 시각을 처음 읽는 곳은 실패 횟수 확인, 두 번째는 비밀번호를 확인한 뒤의 로그인 기록
        time.afterNextRead(() -> time.afterNextRead(() -> jdbc.sql(
                "update member set password_hash = 'changed', session_epoch = session_epoch + 1").update()));

        expectOk(login(late, EMAIL, PASSWORD));

        expectLoggedOut(late);
    }

    @RepeatedTest(3)
    void 옛_비밀번호_로그인과_동시에_바꿔도_그_로그인은_남지_않는다() throws Exception {
        App late = new App();

        List<Integer> statuses = ConcurrentRequests.together(List.of(
                () -> login(late, EMAIL, PASSWORD).statusCode(),
                () -> changePassword(web, PASSWORD, NEW_PASSWORD).statusCode()));

        assertThat(statuses.getFirst()).isIn(200, 422);
        assertThat(statuses.getLast()).isEqualTo(200);
        expectLoggedOut(late);
        expectOk(web.me());
    }

    @Test
    void 로그인과_CSRF_헤더가_있어야_한다() throws Exception {
        expectError(changePassword(new App(), PASSWORD, NEW_PASSWORD), 401, "UNAUTHENTICATED");
        expectError(changePassword(web.copy().withoutCsrf(), PASSWORD, NEW_PASSWORD), 403, "CSRF_INVALID");
    }
}
