package com.gachibook.member;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.member.withdrawal.MemberPurgeJob;
import com.gachibook.support.MemberApiTestBase;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.logging.LogLevel;
import org.springframework.boot.logging.LoggingSystem;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/** 비밀번호, 코드, 토큰, 개인정보가 서버 로그에 남지 않는지 확인 (012 FR-005) */
@ExtendWith(OutputCaptureExtension.class)
class MemberSecretsTest extends MemberApiTestBase {

    private static final String WEB_LOGGER = "org.springframework.web";

    private final LoggingSystem logging = LoggingSystem.get(getClass().getClassLoader());

    @Autowired
    MemberPurgeJob job;

    @AfterEach
    void restore() {
        logging.setLogLevel(WEB_LOGGER, null);
        jdbc.sql("drop trigger if exists fail_purge on member").update();
        jdbc.sql("drop function if exists fail_purge").update();
    }

    @Test
    void 전체_흐름과_실패를_돌려도_로그에_남지_않는다(CapturedOutput output) throws Exception {
        // 개발하면서 켤 수 있는 수준. 요청과 응답 본문을 문자열로 바꿔 남긴다
        logging.setLogLevel(WEB_LOGGER, LogLevel.DEBUG);
        List<String> secrets = new ArrayList<>(List.of(EMAIL, PASSWORD, NEW_PASSWORD, "김가치", "01012345678",
                "010-1234-5678"));
        App app = new App();

        expectOk(requestCode(app, EMAIL));
        String code = codeFromMail(EMAIL);
        expectError(verifyCode(app, EMAIL, wrongCode(code)), 422, "SIGNUP_CODE_INVALID");
        String verification = expectOk(verifyCode(app, EMAIL, code)).get("verificationToken").asString();
        expectCreated(signUp(app, signupForm(EMAIL, verification)));
        secrets.addAll(List.of("\"" + code + "\"", "=" + code, verification, app.accessToken(), app.refreshToken()));
        expectOk(app.me());
        expectOk(app.refresh());

        String reset = resetToken(EMAIL);
        expectOk(confirmReset(app, reset, NEW_PASSWORD));
        expectOk(login(app, EMAIL, NEW_PASSWORD));
        expectOk(changePassword(app, NEW_PASSWORD, PASSWORD));
        secrets.addAll(List.of(reset, app.accessToken(), app.refreshToken()));

        time.advance(Duration.ofMinutes(1));
        mails.setFailing(true);
        expectError(requestCode(app, "other@example.com"), 503, "TEMPORARY_ERROR");
        expectOk(requestReset(app, EMAIL));
        secrets.add("other@example.com");
        awaitLog(output, "재설정 메일");
        mails.setFailing(false);

        expectOk(login(app, EMAIL, PASSWORD));
        expectOk(withdraw(app));
        expectOk(cancelWithdrawal(app, EMAIL, PASSWORD));
        expectOk(withdraw(app));
        time.advance(Duration.ofDays(7));
        jdbc.sql("""
                create function fail_purge() returns trigger language plpgsql as $$
                begin raise exception '시험용 삭제 실패' using detail = old.email; end $$""").update();
        jdbc.sql("""
                create trigger fail_purge before update on member for each row
                when (new.status = 'DELETED') execute function fail_purge()""").update();
        job.run();
        long id = jdbc.sql("select id from member").query(Long.class).single();
        assertThat(output).contains("회원 " + id);
        jdbc.sql("drop trigger fail_purge on member").update();
        job.run();
        assertThat(jdbc.sql("select status from member").query(String.class).single()).isEqualTo("DELETED");

        // 본문이 로그에 남는 수준이었는지 확인
        assertThat(output).contains("SignupForm[가림]");
        // 내장 DB 서버가 스스로 남긴 줄은 우리 서버의 로그가 아님
        String serverLog = output.getAll().lines().filter(line -> !line.contains("EmbeddedPostgres"))
                .collect(Collectors.joining("\n"));
        assertThat(serverLog).contains("시험용 삭제 실패");
        for (String secret : secrets) {
            assertThat(serverLog.contains(secret)).as("로그에 남은 값: %s", secret).isFalse();
        }
    }

    private static void awaitLog(CapturedOutput output, String text) throws InterruptedException {
        for (int i = 0; i < 100 && !output.getAll().contains(text); i++) {
            Thread.sleep(100);
        }
        assertThat(output).contains(text);
    }
}
