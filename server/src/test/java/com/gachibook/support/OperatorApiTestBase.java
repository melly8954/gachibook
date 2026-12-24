package com.gachibook.support;

import static org.assertj.core.api.Assertions.assertThat;

import com.eatthepath.otp.TimeBasedOneTimePasswordGenerator;
import com.gachibook.common.security.Role;
import com.gachibook.operator.account.OperatorAccount;
import com.gachibook.operator.account.OperatorAccountRepository;
import java.net.HttpCookie;
import java.net.http.HttpResponse;
import java.security.InvalidKeyException;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import javax.crypto.spec.SecretKeySpec;
import org.apache.commons.codec.binary.Base32;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import tools.jackson.databind.JsonNode;

/** 실제 운영자 로그인과 실제 공개 API 목록을 쓰는 테스트의 기반. 시계만 바꿔 끼운다 */
@Import({OperatorProbeController.class, MutableClock.Config.class})
public abstract class OperatorApiTestBase extends HttpTestBase {

    protected static final String TEMP_PASSWORD = "Temp-pass-123";
    protected static final String PASSWORD = "New-pass-456";
    protected static final String ME = "/api/admin/me";
    protected static final String OPERATORS = "/api/admin/operators";

    @Autowired
    protected OperatorAccountRepository accounts;

    @Autowired
    protected JdbcClient jdbc;

    @Autowired
    protected PasswordEncoder passwords;

    @Autowired
    protected MutableClock time;

    @BeforeEach
    void clearOperators() {
        // OTP 시간 칸이 테스트 도중에 바뀌지 않게 고정
        time.setTo(Instant.parse("2026-12-24T03:00:00Z"));
        jdbc.sql("truncate operator_account, operator_session, login_failure").update();
    }

    /** 임시 비밀번호만 있는 새 계정 */
    protected OperatorAccount newAccount(String email, Role... roles) {
        return accounts.save(new OperatorAccount("김운영", email, Set.of(roles), passwords.encode(TEMP_PASSWORD),
                time.instant().plus(Duration.ofHours(24))));
    }

    /** 새 계정으로 처음 로그인을 끝까지 마친 운영자 */
    protected Operator enrolled(String email, Role... roles) throws Exception {
        newAccount(email, roles);
        Browser browser = new Browser();
        browser.expectStage(browser.login(email, TEMP_PASSWORD), "PASSWORD_CHANGE_REQUIRED");
        browser.expectStage(browser.changePassword(TEMP_PASSWORD, PASSWORD), "OTP_ENROLLMENT_REQUIRED");
        String key = browser.enroll();
        return new Operator(email, key, browser);
    }

    /** 처음 로그인을 마친 운영자와 그때 쓴 브라우저 */
    protected record Operator(String email, String otpKey, Browser browser) {
    }

    /** 처음 로그인을 마친 최고 관리자의 브라우저 */
    protected Browser superAdmin() throws Exception {
        return enrolled("root@gachibook.example", Role.SUPER_ADMIN).browser();
    }

    protected long idOf(String email) {
        return accounts.findByEmail(email).orElseThrow().getId();
    }

    /** 다른 곳에서 비밀번호와 OTP로 로그인. 앞에서 쓴 코드와 겹치지 않게 시계를 한 칸 돌린다 */
    protected Browser loginAgain(Operator operator) throws Exception {
        time.advance(Duration.ofSeconds(30));
        Browser browser = new Browser();
        browser.expectStage(browser.login(operator.email(), PASSWORD), "OTP_REQUIRED");
        browser.expectStage(browser.otp(code(operator.otpKey())), "ACTIVE");
        return browser;
    }

    /** 인증 앱처럼 지금 시각의 코드를 계산 */
    protected String code(String otpKey) {
        return code(otpKey, Duration.ZERO);
    }

    protected String code(String otpKey, Duration offset) {
        try {
            return new TimeBasedOneTimePasswordGenerator().generateOneTimePasswordString(
                    new SecretKeySpec(new Base32().decode(otpKey), "HmacSHA1"), time.instant().plus(offset), Locale.ROOT);
        } catch (InvalidKeyException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 맞을 수 없는 코드 */
    protected String wrongCode(String otpKey) {
        Set<String> valid = Set.of(code(otpKey), code(otpKey, Duration.ofSeconds(30)),
                code(otpKey, Duration.ofSeconds(-30)));
        return java.util.stream.Stream.of("000000", "111111", "222222", "333333")
                .filter(code -> !valid.contains(code)).findFirst().orElseThrow();
    }

    /** 쿠키와 CSRF 헤더를 이어 보내는 브라우저. 하나가 로그인 하나다 */
    protected class Browser {

        private static final String AUTH = "/api/admin/auth/";
        private final Map<String, HttpCookie> cookies = new HashMap<>();
        private boolean csrf = true;

        // 다른 패키지의 테스트가 만들 수 있게 공개
        public Browser() {
        }

        /** CSRF 헤더를 보내지 않는 브라우저로 바꿈 */
        public Browser withoutCsrf() {
            csrf = false;
            return this;
        }

        public HttpResponse<String> login(String email, String password) throws Exception {
            return post(AUTH + "login", "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password));
        }

        public HttpResponse<String> otp(String code) throws Exception {
            return post(AUTH + "otp", "{\"code\":\"%s\"}".formatted(code));
        }

        public HttpResponse<String> changePassword(String current, String next) throws Exception {
            return post(AUTH + "password", passwords(current, next));
        }

        public HttpResponse<String> changeMyPassword(String current, String next) throws Exception {
            return call("PUT", ME + "/password", passwords(current, next));
        }

        private static String passwords(String current, String next) {
            return "{\"currentPassword\":\"%s\",\"newPassword\":\"%s\"}".formatted(current, next);
        }

        public HttpResponse<String> startEnrollment() throws Exception {
            return post(AUTH + "otp-enrollment", "");
        }

        public HttpResponse<String> confirmEnrollment(String code) throws Exception {
            return post(AUTH + "otp-enrollment/confirm", "{\"code\":\"%s\"}".formatted(code));
        }

        /** OTP 등록을 마치고 인증 앱에 넣은 키를 돌려줌 */
        public String enroll() throws Exception {
            String key = expectOk(startEnrollment()).get("manualKey").asString();
            expectStage(confirmEnrollment(code(key)), "ACTIVE");
            return key;
        }

        public HttpResponse<String> refresh() throws Exception {
            return post(AUTH + "refresh", "");
        }

        public HttpResponse<String> logout() throws Exception {
            return post(AUTH + "logout", "");
        }

        public HttpResponse<String> session() throws Exception {
            return get(AUTH + "session");
        }

        public HttpResponse<String> me() throws Exception {
            return get(ME);
        }

        public HttpResponse<String> get(String path) throws Exception {
            return call("GET", path, null);
        }

        public HttpResponse<String> post(String path, String body) throws Exception {
            // 웹처럼 처음에 CSRF 쿠키를 받아 둠
            if (csrf && !cookies.containsKey("XSRF-TOKEN")) {
                session();
            }
            return call("POST", path, body);
        }

        public HttpResponse<String> put(String path, String body) throws Exception {
            return call("PUT", path, body);
        }

        private HttpResponse<String> call(String method, String path, String body) throws Exception {
            HttpResponse<String> response = send(method, path, request -> {
                String cookie = cookies.values().stream()
                        .filter(c -> (path + "/").startsWith(c.getPath().endsWith("/") ? c.getPath() : c.getPath() + "/"))
                        .map(c -> c.getName() + "=" + c.getValue()).collect(Collectors.joining("; "));
                if (!cookie.isEmpty()) {
                    request.header("Cookie", cookie);
                }
                if (csrf && cookies.containsKey("XSRF-TOKEN")) {
                    request.header("X-XSRF-TOKEN", cookies.get("XSRF-TOKEN").getValue());
                }
                if (body != null) {
                    request.header("Content-Type", "application/json")
                            .method(method, java.net.http.HttpRequest.BodyPublishers.ofString(body));
                }
                return request;
            });
            response.headers().allValues("Set-Cookie").stream().flatMap(c -> HttpCookie.parse(c).stream())
                    .forEach(c -> {
                        if (c.getMaxAge() == 0) {
                            cookies.remove(c.getName());
                        } else {
                            cookies.put(c.getName(), c);
                        }
                    });
            return response;
        }

        public String cookie(String name) {
            return cookies.get(name).getValue();
        }

        public Set<String> cookieNames() {
            return cookies.keySet();
        }

        /** 이 브라우저와 같은 쿠키를 가진 브라우저 */
        public Browser copy() {
            Browser copy = new Browser();
            copy.cookies.putAll(cookies);
            return copy;
        }

        public JsonNode expectStage(HttpResponse<String> response, String stage) {
            JsonNode data = expectOk(response);
            assertThat(data.get("stage").asString()).isEqualTo(stage);
            return data;
        }

        public void expectWrongStage(HttpResponse<String> response, String currentStage) {
            assertThat(expectError(response, 409, "ALREADY_PROCESSED").at("/details/currentStatus").asString())
                    .isEqualTo(currentStage);
        }

        public void expectLoggedOut() throws Exception {
            expectError(me(), 401, "UNAUTHENTICATED");
            expectError(session(), 401, "UNAUTHENTICATED");
            expectError(refresh(), 401, "UNAUTHENTICATED");
        }
    }
}
