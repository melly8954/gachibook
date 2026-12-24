package com.gachibook.member.withdrawal;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.MemberApiTestBase;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** 삭제 예정 시각이 지났지만 삭제 작업이 아직 돌지 않은 동안 (004 research R8, R9) */
class PurgeGapTest extends MemberApiTestBase {

    @Autowired
    MemberPurgeJob job;

    private final Web web = new Web();
    private long oldId;

    @BeforeEach
    void withdrawn() throws Exception {
        oldId = withdrawnMember(EMAIL).getId();
    }

    @Test
    void 로그인과_철회는_없는_계정과_같다() throws Exception {
        time.advance(Duration.ofDays(7));

        expectError(login(web, EMAIL, PASSWORD), 422, "LOGIN_FAILED");
        expectError(cancelWithdrawal(web, EMAIL, PASSWORD), 422, "LOGIN_FAILED");
    }

    @Test
    void 재설정_메일을_보내지_않고_받은_링크도_쓸_수_없다() throws Exception {
        time.advance(Duration.ofDays(7).minusMinutes(1));
        String token = resetToken(EMAIL);
        time.advance(Duration.ofMinutes(1));

        expectError(web.post(AUTH + "password-resets/verify", body(Map.of("token", token))),
                422, "PASSWORD_RESET_LINK_INVALID");
        expectError(confirmReset(web, token, NEW_PASSWORD), 422, "PASSWORD_RESET_LINK_INVALID");

        expectOk(requestReset(web, EMAIL));
        // 뒤에서 처리하므로, 나중에 요청한 다른 회원의 메일이 먼저 온 것으로 확인
        newMember("other@example.com");
        assertThat(resetToken("other@example.com")).isNotEmpty();
        assertThat(mails.pending()).isEmpty();
    }

    @Test
    void 같은_이메일로_새로_가입할_수_있다() throws Exception {
        time.advance(Duration.ofDays(7));

        expectCreated(signUp(web, signupForm(EMAIL, verifiedToken(web, EMAIL))));

        expectNewMember();
    }

    @Test
    void 코드를_받은_뒤_작업이_돌아도_가입할_수_있다() throws Exception {
        time.advance(Duration.ofDays(7));
        expectOk(requestCode(web, EMAIL));
        String code = codeFromMail(EMAIL);
        job.run();
        String token = expectOk(verifyCode(web, EMAIL, code)).get("verificationToken").asString();
        job.run();

        expectCreated(signUp(web, signupForm(EMAIL, token)));

        expectNewMember();
    }

    @Test
    void 확인할_때_먼저_지워지고_이어서_작업이_돌아도_가입할_수_있다() throws Exception {
        time.advance(Duration.ofDays(7));
        String token = verifiedToken(web, EMAIL);
        assertThat(jdbc.sql("select status from member").query(String.class).single()).isEqualTo("DELETED");
        job.run();

        expectCreated(signUp(web, signupForm(EMAIL, token)));

        expectNewMember();
    }

    private void expectNewMember() throws Exception {
        assertThat(expectOk(web.me()).get("id").asLong()).isNotEqualTo(oldId);
        assertThat(jdbc.sql("select status from member where id = ?").param(oldId).query(String.class).single())
                .isEqualTo("DELETED");
    }
}
