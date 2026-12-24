package com.gachibook.member.signup;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.ConcurrentRequests;
import com.gachibook.support.ConcurrentRequests.Sql;
import com.gachibook.support.MemberApiTestBase;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SignupConcurrencyTest extends MemberApiTestBase {

    @Test
    void 같은_확인_토큰으로_동시에_가입하면_하나만_된다() throws Exception {
        Map<String, Object> form = signupForm(EMAIL, verifiedToken(new Web(), EMAIL));

        List<HttpResponse<String>> responses = ConcurrentRequests.together(
                List.of(() -> signUp(new App(), form), () -> signUp(new App(), form)));

        assertThat(responses).extracting(HttpResponse::statusCode).containsExactlyInAnyOrder(201, 422);
        responses.stream().filter(response -> response.statusCode() == 422)
                .forEach(response -> expectError(response, 422, "SIGNUP_VERIFICATION_EXPIRED"));
        assertThat(count("member")).isEqualTo(1);
        assertThat(count("terms_consent")).isEqualTo(2);
    }

    @Test
    void 확인을_지난_뒤_먼저_가입된_이메일이면_이미_가입한_이메일로_알린다() throws Exception {
        App app = new App();
        Map<String, Object> form = signupForm(EMAIL, verifiedToken(app, EMAIL));
        Sql other = Sql.of("""
                insert into member (email, password_hash, name, phone, status, session_epoch, version, created_at,
                                    updated_at)
                values ('gachi@example.com', 'hash', '이먼저', '01000000000', 'ACTIVE', 0, 0, now(), now())""");

        HttpResponse<String> response =
                ConcurrentRequests.duringUncommitted(dataSource, other, () -> signUp(app, form));

        expectError(response, 422, "SIGNUP_EMAIL_TAKEN");
        // 이미 저장된 뒤에 다시 보내도 같음
        expectError(signUp(app, form), 422, "SIGNUP_EMAIL_TAKEN");
        assertThat(count("member")).isEqualTo(1);
    }
}
