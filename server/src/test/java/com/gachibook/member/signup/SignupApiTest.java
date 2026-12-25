package com.gachibook.member.signup;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.MemberApiTestBase;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class SignupApiTest extends MemberApiTestBase {

    // 새 약관을 넣은 테스트가 다른 테스트에 남지 않게 함
    @AfterEach
    void removeNewTerms() {
        jdbc.sql("truncate terms_consent").update();
        jdbc.sql("delete from terms_version where version_no > 1").update();
    }

    @Test
    void 웹에서_가입하면_바로_로그인되고_동의_두_건이_남는다() throws Exception {
        expectSignedUp(new Web());
    }

    @Test
    void 앱에서_가입하면_바로_로그인되고_동의_두_건이_남는다() throws Exception {
        expectSignedUp(new App());
    }

    private void expectSignedUp(Client client) throws Exception {
        Map<String, Object> form = signupForm("Gachi@Example.com", verifiedToken(client, EMAIL));
        form.put("name", " 김가치 ");
        expectCreated(signUp(client, form));

        JsonNode me = expectOk(client.me());
        assertThat(me.propertyNames()).containsExactlyInAnyOrder("id", "email", "name", "phone", "version", "host");
        assertThat(me.get("email").asString()).isEqualTo(EMAIL);
        assertThat(me.get("name").asString()).isEqualTo("김가치");
        assertThat(me.get("phone").asString()).isEqualTo("01012345678");
        assertThat(me.get("version").asLong()).isZero();
        assertThat(jdbc.sql("select terms_version_id from terms_consent where member_id = ? order by id")
                .param(me.get("id").asLong()).query(Long.class).list())
                .containsExactly(currentTerms("TERMS_OF_SERVICE"), currentTerms("PRIVACY_CONSENT"));
        assertThat(count("email_verification")).isZero();
        assertThat(jdbc.sql("select password_hash from member").query(String.class).single()).startsWith("{bcrypt}");
    }

    @Test
    void 잘못된_입력은_칸을_알려_주고_가입되지_않는다() throws Exception {
        Web web = new Web();
        Map<String, Object> form = signupForm(EMAIL, verifiedToken(web, EMAIL));

        expectInvalid(web, form, "ageConfirmed", false);
        expectInvalid(web, form, "ageConfirmed", null);
        expectInvalid(web, form, "termsOfServiceId", null);
        expectInvalid(web, form, "privacyConsentId", null);
        for (String password : new String[] {null, "", "Ab1!", "abcdefgh1", "abcdefgh!", "12345678!",
                "Aa1!" + "a".repeat(69)}) {
            expectInvalid(web, form, "password", password);
        }
        expectInvalid(web, form, "phone", "02-1234-5678");
        expectInvalid(web, form, "phone", null);
        expectInvalid(web, form, "name", "가".repeat(51));
        expectInvalid(web, form, "name", "  ");
        expectInvalid(web, form, "email", "gachi");
        assertThat(count("member")).isZero();

        expectCreated(signUp(web, form));
    }

    @Test
    void 여러_칸이_틀리면_한꺼번에_알려_준다() throws Exception {
        Web web = new Web();
        Map<String, Object> form = signupForm(EMAIL, "token");
        form.putAll(Map.of("password", "short", "name", "", "phone", "1", "ageConfirmed", false));

        assertThat(invalidFields(signUp(web, form)))
                .containsExactlyInAnyOrder("password", "name", "phone", "ageConfirmed");
    }

    private void expectInvalid(Client client, Map<String, Object> valid, String field, Object value) throws Exception {
        Map<String, Object> form = new HashMap<>(valid);
        form.put(field, value);
        assertThat(invalidFields(signUp(client, form))).as("%s=%s", field, value).containsExactly(field);
    }

    private List<String> invalidFields(HttpResponse<String> response) {
        return expectError(response, 400, "VALIDATION_FAILED").get("fieldErrors").valueStream()
                .map(error -> error.get("field").asString()).toList();
    }

    @Test
    void 다른_회원과_같은_연락처로도_가입한다() throws Exception {
        newMember("other@example.com");
        Web web = new Web();

        expectCreated(signUp(web, signupForm(EMAIL, verifiedToken(web, EMAIL))));

        assertThat(jdbc.sql("select count(*) from member where phone = '01012345678'").query(Integer.class).single())
                .isEqualTo(2);
    }

    @Test
    void 이메일을_확인하지_않으면_가입할_수_없다() throws Exception {
        Web web = new Web();
        String othersToken = verifiedToken(web, "other@example.com");

        expectVerificationExpired(signUp(web, signupForm(EMAIL, null)));
        expectVerificationExpired(signUp(web, signupForm(EMAIL, othersToken)));
        // 코드만 받고 확인하지 않은 이메일
        expectOk(requestCode(web, EMAIL));
        expectVerificationExpired(signUp(web, signupForm(EMAIL, othersToken)));
        assertThat(count("member")).isZero();
    }

    @Test
    void 확인한_뒤_30분이_지나면_가입할_수_없다() throws Exception {
        Web web = new Web();
        String token = verifiedToken(web, EMAIL);

        time.advance(Duration.ofMinutes(30));
        expectVerificationExpired(signUp(web, signupForm(EMAIL, token)));

        time.advance(Duration.ofSeconds(-1));
        expectCreated(signUp(web, signupForm(EMAIL, token)));
        // 한 번 쓴 토큰
        expectVerificationExpired(signUp(web, signupForm(EMAIL, token)));
    }

    // 003 수용 시나리오 4
    @Test
    void 약관이_바뀌면_거절하고_같은_확인_토큰으로_다시_가입할_수_있다() throws Exception {
        Web web = new Web();
        Map<String, Object> form = signupForm(EMAIL, verifiedToken(web, EMAIL));
        long v2 = jdbc.sql("""
                insert into terms_version (type, version_no, body, effective_date, version, created_at, updated_at)
                values ('TERMS_OF_SERVICE', 2, 'v2', '2027-01-05', 0, '2026-12-28 00:00+09', now()) returning id""")
                .query(Long.class).single();

        expectError(signUp(web, form), 422, "TERMS_OUTDATED");
        assertThat(count("member")).isZero();
        assertThat(count("member_session")).isZero();
        expectError(web.me(), 401, "UNAUTHENTICATED");

        form.put("termsOfServiceId", v2);
        expectCreated(signUp(web, form));
        expectOk(web.me());
    }

    private void expectVerificationExpired(HttpResponse<String> response) {
        expectError(response, 422, "SIGNUP_VERIFICATION_EXPIRED");
    }
}
