package com.gachibook.member.withdrawal;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.ConcurrentRequests;
import com.gachibook.support.ConcurrentRequests.Sql;
import com.gachibook.support.MemberApiTestBase;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * 같은 이메일의 처리가 겹치는 경우 (004 research R9)
 *
 * <p>회원 행을 다른 트랜잭션이 잠근 동안 요청들을 함께 보내, 앞의 잠금을 쥔 채 회원 행에서 만나게 한다.
 */
class PurgeConcurrencyTest extends MemberApiTestBase {

    private static final Sql LOCK_MEMBERS = Sql.of("select * from member for update");

    @Autowired
    MemberPurgeJob job;

    @Test
    void 재설정과_로그인과_철회() throws Exception {
        newMember(EMAIL);
        String token = resetToken(EMAIL);

        expectNoServerError(() -> confirmReset(new App(), token, NEW_PASSWORD).statusCode(),
                () -> login(new App(), EMAIL, PASSWORD).statusCode(),
                () -> cancelWithdrawal(new App(), EMAIL, PASSWORD).statusCode());
        expectOk(login(new App(), EMAIL, NEW_PASSWORD));
    }

    @Test
    void 비밀번호_변경과_로그인과_철회() throws Exception {
        newMember(EMAIL);
        Web web = new Web();
        expectOk(login(web, EMAIL, PASSWORD));

        // 같은 브라우저의 로그인은 이전 로그인 기록도 지움
        expectNoServerError(() -> changePassword(web.copy(), PASSWORD, NEW_PASSWORD).statusCode(),
                () -> login(web.copy(), EMAIL, PASSWORD).statusCode(),
                () -> cancelWithdrawal(web.copy(), EMAIL, PASSWORD).statusCode());
    }

    @Test
    void 탈퇴와_같은_브라우저의_로그인() throws Exception {
        newMember(EMAIL);
        Web web = new Web();
        expectOk(login(web, EMAIL, PASSWORD));

        expectNoServerError(() -> withdraw(web.copy()).statusCode(),
                () -> login(web.copy(), EMAIL, PASSWORD).statusCode());
    }

    @Test
    void 삭제와_로그인과_철회와_가입() throws Exception {
        withdrawnMember(EMAIL);
        time.advance(Duration.ofDays(7));
        App app = new App();
        expectOk(requestCode(app, EMAIL));
        String code = codeFromMail(EMAIL);

        // 코드 확인이 작업과 같은 회원을 지우려 함
        expectNoServerError(this::runJob, () -> verifyCode(app, EMAIL, code).statusCode(),
                () -> login(new App(), EMAIL, PASSWORD).statusCode(),
                () -> cancelWithdrawal(new App(), EMAIL, PASSWORD).statusCode());
        assertThat(status()).isEqualTo("DELETED");
    }

    @Test
    void 가입과_로그인과_철회() throws Exception {
        App app = new App();
        Map<String, Object> form = signupForm(EMAIL, verifiedToken(app, EMAIL));

        assertThat(ConcurrentRequests.together(List.<Callable<Integer>>of(() -> signUp(app, form).statusCode(),
                () -> login(new App(), EMAIL, PASSWORD).statusCode(),
                () -> cancelWithdrawal(new App(), EMAIL, PASSWORD).statusCode()))).allMatch(code -> code < 500);
        expectOk(app.me());
    }

    @Test
    void 재설정과_삭제() throws Exception {
        withdrawnMember(EMAIL);
        time.advance(Duration.ofDays(7).minusMinutes(1));
        String token = resetToken(EMAIL);

        ConcurrentRequests.duringUncommitted(dataSource, LOCK_MEMBERS, connection -> {
            // 재설정이 회원을 기다리는 동안 7일이 지남
            time.advance(Duration.ofMinutes(1));
        }, () -> confirmReset(new App(), token, NEW_PASSWORD).statusCode());
        expectNoServerError(this::runJob, () -> confirmReset(new App(), token, NEW_PASSWORD).statusCode());

        assertThat(status()).isEqualTo("DELETED");
        assertThat(count("password_reset")).isZero();
    }

    @Test
    void 철회가_기다리는_동안_7일이_지나면_되살리지_않는다() throws Exception {
        withdrawnMember(EMAIL);
        time.advance(Duration.ofDays(7).minusSeconds(1));

        var response = ConcurrentRequests.duringUncommitted(dataSource, LOCK_MEMBERS,
                connection -> time.advance(Duration.ofSeconds(1)),
                () -> cancelWithdrawal(new App(), EMAIL, PASSWORD));

        expectError(response, 422, "LOGIN_FAILED");
        job.run();
        assertThat(status()).isEqualTo("DELETED");
    }

    @Test
    void 삭제가_기다리는_동안_철회되면_지우지_않는다() throws Exception {
        withdrawnMember(EMAIL);
        time.advance(Duration.ofDays(7));
        Sql cancelled = Sql.of("""
                update member set status = 'ACTIVE', withdrawn_at = null, deletion_scheduled_at = null,
                                  version = version + 1""");

        ConcurrentRequests.duringUncommitted(dataSource, cancelled, this::runJob);

        assertThat(status()).isEqualTo("ACTIVE");
        expectOk(login(new App(), EMAIL, PASSWORD));
    }

    @SafeVarargs
    private void expectNoServerError(Callable<Integer>... requests) throws Exception {
        List<Integer> statuses = ConcurrentRequests.duringUncommitted(dataSource, LOCK_MEMBERS, connection -> {
            try {
                // 나머지 요청도 잠금을 기다릴 시간. 늦어도 결과는 같고 겹치는 정도만 줄어듦
                Thread.sleep(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, () -> ConcurrentRequests.together(List.of(requests)));
        assertThat(statuses).allMatch(status -> status < 500);
    }

    private int runJob() {
        job.run();
        return 200;
    }

    private String status() {
        return jdbc.sql("select status from member").query(String.class).single();
    }
}
