package com.gachibook.member.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.mail.Mail;
import com.gachibook.support.MemberApiTestBase;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.node.ObjectNode;

/** 요청의 응답만으로 가입 여부를 알 수 없는지 확인 (C-07, C-09, 004 research R4, R5) */
class AccountExistenceTest extends MemberApiTestBase {

    private static final String NONE = "none@example.com";
    private static final String WITHDRAWN = "withdrawn@example.com";

    private final Web web = new Web();

    @FunctionalInterface
    private interface Request {

        HttpResponse<String> send(String email) throws Exception;
    }

    @BeforeEach
    void members() throws Exception {
        newMember(EMAIL);
        withdrawnMember(WITHDRAWN);
    }

    @Test
    void 코드_요청() throws Exception {
        expectSame(200, email -> requestCode(web, email));
        assertThat(mails.pending()).extracting(Mail::to).containsExactly(EMAIL, NONE, WITHDRAWN);
        // 다시 보내면 똑같이 제한에 걸림
        expectSame(429, email -> requestCode(web, email));
    }

    @Test
    void 재설정_요청() throws Exception {
        expectSame(200, email -> requestReset(web, email));
        assertThat(List.of(mails.take().to(), mails.take().to())).containsExactlyInAnyOrder(EMAIL, WITHDRAWN);

        expectSame(429, email -> requestReset(web, email));
        for (int i = 0; i < 4; i++) {
            time.advance(Duration.ofMinutes(1));
            expectSame(200, email -> requestReset(web, email));
        }
        time.advance(Duration.ofMinutes(1));
        expectSame(429, email -> requestReset(web, email));
    }

    @Test
    void 메일_서버가_멈추거나_실패해도_재설정_요청은_바로_같은_응답을_준다() throws Exception {
        mails.hold();
        long started = System.nanoTime();
        expectSame(200, email -> requestReset(web, email));
        // 가짜 메일은 10초까지 멈춰 있음
        assertThat(Duration.ofNanos(System.nanoTime() - started)).isLessThan(Duration.ofSeconds(8));
        mails.resume();
        mails.take();
        mails.take();

        time.advance(Duration.ofMinutes(1));
        mails.setFailing(true);
        expectSame(200, email -> requestReset(web, email));
    }

    @Test
    void 로그인_실패() throws Exception {
        expectSame(422, email -> login(web, email, "Wrong-pass-1"));
        expectSame(422, email -> cancelWithdrawal(web, email, "Wrong-pass-1"));
    }

    private void expectSame(int status, Request request) throws Exception {
        List<Object> bodies = new ArrayList<>();
        for (String email : new String[] {EMAIL, NONE, WITHDRAWN}) {
            HttpResponse<String> response = request.send(email);
            assertThat(response.statusCode()).as(response.body()).isEqualTo(status);
            ObjectNode body = (ObjectNode) mapper.readTree(response.body());
            // 요청마다 다른 로그 번호는 비교하지 않음
            if (body.get("error") instanceof ObjectNode error) {
                error.remove("traceId");
            }
            bodies.add(body);
        }
        assertThat(bodies).allMatch(bodies.getFirst()::equals);
    }
}
