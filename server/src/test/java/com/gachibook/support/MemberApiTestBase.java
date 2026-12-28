package com.gachibook.support;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.mail.Mail;
import com.gachibook.member.account.Member;
import com.gachibook.member.account.MemberRepository;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 실제 회원 로그인과 실제 공개 API 목록을 쓰는 테스트의 기반. 시계와 메일만 바꿔 끼운다 */
@Import(MutableClock.Config.class)
public abstract class MemberApiTestBase extends HttpTestBase {

    protected static final String AUTH = "/api/auth/";
    protected static final String ME = "/api/me";
    protected static final String EMAIL = "gachi@example.com";
    protected static final String PASSWORD = "Member-pass-1";

    protected static final String NEW_PASSWORD = "Changed-pass-2";

    // 토큰은 서버로 보내지 않는 # 뒤에 있음
    private static final Pattern RESET_LINK =
            Pattern.compile("http://web\\.test/password-reset/confirm#token=([A-Za-z0-9_-]{43})(?![A-Za-z0-9_-])");
    private static final Pattern CODE = Pattern.compile("(?<![0-9])[0-9]{6}(?![0-9])");

    // 일부러 느린 해시라 회원을 만들 때마다 계산하지 않음
    private static String passwordHash;

    @Autowired
    protected MemberRepository members;

    @Autowired
    protected JdbcClient jdbc;

    @Autowired
    protected DataSource dataSource;

    @Autowired
    protected PasswordEncoder passwords;

    @Autowired
    protected MutableClock time;

    @Autowired
    protected FakeMailSender mails;

    @Autowired
    protected JsonMapper mapper;

    // 실제 HTTP로 요청해 되돌릴 수 없으므로 직접 비움
    @BeforeEach
    void clearMembers() {
        // V5의 약관 v1이 시행된 뒤의 시각
        time.setTo(Instant.parse("2027-01-05T03:00:00Z"));
        jdbc.sql("""
                truncate member, member_session, password_reset, email_verification, mail_send_limit,
                         terms_consent, login_failure, host, host_space_image, host_review, host_name,
                         host_suspension, program, program_image, program_schedule, schedule_session, booking,
                         booking_history, notification, notification_setting, notification_device, push_delivery,
                         banner, recommended_program, schedule_announcement""").update();
        mails.clear();
    }

    // 실패한 테스트가 멈춰 둔 메일이 서버를 붙잡지 않게 함
    @AfterEach
    void releaseMails() {
        mails.clear();
    }

    /** 가입 절차 없이 바로 만든 회원. 비밀번호는 {@link #PASSWORD}다 */
    protected Member newMember(String email) {
        if (passwordHash == null) {
            passwordHash = passwords.encode(PASSWORD);
        }
        return members.save(new Member(email, passwordHash, "김가치", "010-1234-5678"));
    }

    protected String body(Map<String, ?> values) {
        return mapper.writeValueAsString(values);
    }

    protected int count(String table) {
        return jdbc.sql("select count(*) from " + table).query(Integer.class).single();
    }

    protected long currentTerms(String type) {
        return jdbc.sql("select id from terms_version where type = :type and version_no = 1").param("type", type)
                .query(Long.class).single();
    }

    /** 가장 먼저 온 메일을 꺼내 그 안의 인증 코드를 읽음 */
    protected String codeFromMail(String email) {
        Mail mail = mails.take();
        assertThat(mail.to()).isEqualTo(email);
        Matcher code = CODE.matcher(mail.text());
        assertThat(code.find()).isTrue();
        return code.group();
    }

    protected static String wrongCode(String code) {
        return code.equals("000000") ? "111111" : "000000";
    }

    /** 가입 요청의 올바른 값. 칸을 바꿔 잘못된 요청을 만든다 */
    protected Map<String, Object> signupForm(String email, String verificationToken) {
        Map<String, Object> form = new LinkedHashMap<>();
        form.put("email", email);
        form.put("verificationToken", verificationToken);
        form.put("password", PASSWORD);
        form.put("name", "김가치");
        form.put("phone", "010-1234-5678");
        form.put("ageConfirmed", true);
        form.put("termsOfServiceId", currentTerms("TERMS_OF_SERVICE"));
        form.put("privacyConsentId", currentTerms("PRIVACY_CONSENT"));
        return form;
    }

    /** 웹과 앱이 같은 API를 부르는 방법 */
    protected interface Client {

        HttpResponse<String> get(String path) throws Exception;

        HttpResponse<String> post(String path, String body) throws Exception;

        HttpResponse<String> put(String path, String body) throws Exception;

        HttpResponse<String> refresh() throws Exception;

        HttpResponse<String> logout() throws Exception;

        default HttpResponse<String> me() throws Exception {
            return get(ME);
        }
    }

    protected HttpResponse<String> requestCode(Client client, String email) throws Exception {
        return client.post(AUTH + "email-codes", body(Map.of("email", email)));
    }

    protected HttpResponse<String> verifyCode(Client client, String email, String code) throws Exception {
        return client.post(AUTH + "email-codes/verify", body(Map.of("email", email, "code", code)));
    }

    protected HttpResponse<String> signUp(Client client, Map<String, Object> form) throws Exception {
        return client.post(AUTH + "signup", body(form));
    }

    protected HttpResponse<String> login(Client client, String email, String password) throws Exception {
        return login(client, email, password, false);
    }

    protected HttpResponse<String> login(Client client, String email, String password, boolean remember)
            throws Exception {
        return client.post(AUTH + "login", body(Map.of("email", email, "password", password, "remember", remember)));
    }

    /** 코드를 받아 확인까지 마치고 확인 토큰을 돌려줌 */
    protected String verifiedToken(Client client, String email) throws Exception {
        expectOk(requestCode(client, email));
        return expectOk(verifyCode(client, email, codeFromMail(email))).get("verificationToken").asString();
    }

    protected HttpResponse<String> requestReset(Client client, String email) throws Exception {
        return client.post(AUTH + "password-resets", body(Map.of("email", email)));
    }

    protected HttpResponse<String> confirmReset(Client client, String token, String newPassword) throws Exception {
        return client.post(AUTH + "password-resets/confirm", body(Map.of("token", token, "newPassword", newPassword)));
    }

    /** 재설정 메일을 받아 링크의 토큰을 돌려줌 */
    protected String resetToken(String email) throws Exception {
        expectOk(requestReset(new App(), email));
        return resetTokenFromMail(email);
    }

    protected String resetTokenFromMail(String email) {
        Mail mail = mails.take();
        assertThat(mail.to()).isEqualTo(email);
        Matcher link = RESET_LINK.matcher(mail.text());
        assertThat(link.find()).as(mail.text()).isTrue();
        return link.group(1);
    }

    protected HttpResponse<String> changePassword(Client client, String current, String next) throws Exception {
        return client.put(ME + "/password", body(Map.of("currentPassword", current, "newPassword", next)));
    }

    protected HttpResponse<String> withdraw(Client client) throws Exception {
        return client.post(ME + "/withdrawal", "{}");
    }

    protected HttpResponse<String> cancelWithdrawal(Client client, String email, String password) throws Exception {
        return client.post(AUTH + "withdrawal-cancellation",
                body(Map.of("email", email, "password", password, "remember", false)));
    }

    /** 가입한 뒤 로그인하고 탈퇴까지 마친 회원 */
    protected Member withdrawnMember(String email) throws Exception {
        Member member = newMember(email);
        App app = new App();
        expectOk(login(app, email, PASSWORD));
        expectOk(withdraw(app));
        return member;
    }

    /** 개인정보를 지운 상태로 바꿈 */
    protected void erase(long memberId) {
        assertThat(jdbc.sql("""
                update member set status = 'DELETED', deleted_at = now(), withdrawn_at = now(),
                       deletion_scheduled_at = now(), email = null, password_hash = null, name = null, phone = null
                 where id = ?""").param(memberId).update()).isEqualTo(1);
    }

    protected void expectLoggedOut(Client client) throws Exception {
        expectError(client.me(), 401, "UNAUTHENTICATED");
        expectError(client.refresh(), 401, "UNAUTHENTICATED");
    }

    /** 쿠키로 로그인하는 웹. 하나가 브라우저 하나다 */
    protected class Web extends CookieBrowser implements Client {

        // 다른 패키지의 테스트가 만들 수 있게 공개
        public Web() {
            super(MemberApiTestBase.this);
        }

        /** CSRF 헤더를 보내지 않는 브라우저로 바꿈 */
        public Web withoutCsrf() {
            stopSendingCsrf();
            return this;
        }

        /** 이 브라우저와 같은 쿠키를 가진 브라우저 */
        public Web copy() {
            Web copy = new Web();
            copy.copyCookiesFrom(this);
            return copy;
        }

        @Override
        public HttpResponse<String> refresh() throws Exception {
            return post(AUTH + "refresh", null);
        }

        @Override
        public HttpResponse<String> logout() throws Exception {
            return post(AUTH + "logout", null);
        }
    }

    /** 본문으로 받은 토큰을 저장해 두고 쓰는 앱. 쿠키는 저장하지 않는다 */
    protected class App implements Client {

        private String accessToken;
        private String refreshToken;

        public App() {
        }

        @Override
        public HttpResponse<String> get(String path) throws Exception {
            return send("GET", path, this::headers);
        }

        @Override
        public HttpResponse<String> post(String path, String body) throws Exception {
            return sendTokens("POST", path, body);
        }

        @Override
        public HttpResponse<String> put(String path, String body) throws Exception {
            return sendTokens("PUT", path, body);
        }

        private HttpResponse<String> sendTokens(String method, String path, String body) throws Exception {
            HttpResponse<String> response = sendJson(method, path, this::headers, body);
            if (response.statusCode() < 300) {
                JsonNode tokens = mapper.readTree(response.body()).path("data").path("tokens");
                if (tokens.isObject()) {
                    accessToken = tokens.get("accessToken").asString();
                    refreshToken = tokens.get("refreshToken").asString();
                }
            }
            return response;
        }

        private HttpRequest.Builder headers(HttpRequest.Builder request) {
            request.header("X-Client-Type", "APP");
            return accessToken == null ? request : request.header("Authorization", "Bearer " + accessToken);
        }

        @Override
        public HttpResponse<String> refresh() throws Exception {
            return post(AUTH + "refresh", refreshBody());
        }

        @Override
        public HttpResponse<String> logout() throws Exception {
            return post(AUTH + "logout", refreshBody());
        }

        private String refreshBody() {
            return refreshToken == null ? "{}" : body(Map.of("refreshToken", refreshToken));
        }

        public String accessToken() {
            return accessToken;
        }

        public String refreshToken() {
            return refreshToken;
        }
    }
}
