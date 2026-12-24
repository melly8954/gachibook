package com.gachibook.member.signup;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.ConcurrentRequests;
import com.gachibook.support.MemberApiTestBase;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Collections;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class MailSendLimitTest extends MemberApiTestBase {

    @Autowired
    MailSendLimiter limiter;

    private final Web web = new Web();

    @Test
    void 육십_초_안에는_다시_보내지_않는다() throws Exception {
        expectOk(requestCode(web, EMAIL));
        time.advance(Duration.ofMillis(30_500));
        expectLimited(requestCode(web, "GACHI@example.com"), 30);
        // 다른 이메일은 따로 셈
        expectOk(requestCode(web, "other@example.com"));

        time.advance(Duration.ofMillis(29_500));
        expectOk(requestCode(web, EMAIL));
        assertThat(mails.pending()).hasSize(3);
    }

    @Test
    void 한_시간에_다섯_번까지만_보낸다() throws Exception {
        for (int i = 0; i < 4; i++) {
            expectOk(requestCode(web, EMAIL));
            time.advance(Duration.ofMinutes(1));
        }
        // 다섯 번째부터는 1시간이 지나야 다시 받을 수 있음
        assertThat(expectOk(requestCode(web, EMAIL)).get("resendAfterSeconds").asLong()).isEqualTo(56 * 60);

        time.advance(Duration.ofMinutes(1));
        expectLimited(requestCode(web, EMAIL), 55 * 60);
        assertThat(mails.pending()).hasSize(5);

        time.advance(Duration.ofMinutes(55));
        expectOk(requestCode(web, EMAIL));
    }

    @Test
    void 용도가_다르면_따로_센다() throws Exception {
        expectOk(requestCode(web, EMAIL));

        assertThat(limiter.reserve(MailPurpose.PASSWORD_RESET, EMAIL).nextAfterSeconds()).isEqualTo(60);
    }

    @Test
    void 동시에_두_번_요청하면_한_통만_간다() throws Exception {
        App app = new App();
        Callable<HttpResponse<String>> request = () -> requestCode(app, EMAIL);

        assertThat(ConcurrentRequests.together(Collections.nCopies(2, request)).stream().map(HttpResponse::statusCode))
                .containsExactlyInAnyOrder(200, 429);
        assertThat(mails.pending()).hasSize(1);
    }

    @Test
    void 메일이_실패하면_알리고_바로_다시_받을_수_있다() throws Exception {
        mails.setFailing(true);
        for (int i = 0; i < 6; i++) {
            expectError(requestCode(web, EMAIL), 503, "TEMPORARY_ERROR");
        }
        mails.setFailing(false);
        verifiedToken(web, EMAIL);

        // 먼저 보낸 기록이 있으면 그 횟수와 시각으로 되돌아감
        time.advance(Duration.ofMinutes(1));
        String before = limitRow();
        mails.setFailing(true);
        expectError(requestCode(web, EMAIL), 503, "TEMPORARY_ERROR");
        assertThat(limitRow()).isEqualTo(before);
    }

    private String limitRow() {
        return jdbc.sql("select * from mail_send_limit").query().singleRow().toString();
    }

    private void expectLimited(HttpResponse<String> response, long retryAfterSeconds) {
        assertThat(expectError(response, 429, "MAIL_SEND_LIMITED").at("/details/retryAfterSeconds").asLong())
                .isEqualTo(retryAfterSeconds);
    }
}
