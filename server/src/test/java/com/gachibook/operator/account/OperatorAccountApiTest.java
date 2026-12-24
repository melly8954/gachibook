package com.gachibook.operator.account;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.login.PasswordPolicy;
import com.gachibook.common.security.Role;
import com.gachibook.support.OperatorApiTestBase;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

class OperatorAccountApiTest extends OperatorApiTestBase {

    private static final String EMAIL = "new@gachibook.example";
    private Browser admin;

    @BeforeEach
    void login() throws Exception {
        admin = superAdmin();
    }

    @Test
    void 만든_계정은_임시_비밀번호로_처음_로그인한다() throws Exception {
        JsonNode created = expectCreated(create(" 김겸직 ", " New@Gachibook.example ", "\"CONTENT\",\"OPERATIONS\""));
        String tempPassword = created.get("tempPassword").asString();

        assertThat(created.propertyNames()).containsExactlyInAnyOrder("id", "tempPassword", "tempPasswordExpiresAt");
        assertThat(tempPassword).hasSize(16);
        assertThat(PasswordPolicy.check(tempPassword)).isEmpty();
        assertThat(created.get("tempPasswordExpiresAt").asString()).isEqualTo("2026-12-25T12:00:00+09:00");
        JsonNode detail = expectOk(admin.get(path(created.get("id").asLong())));
        assertThat(detail.propertyNames()).containsExactlyInAnyOrder("id", "name", "email", "roles", "active",
                "otpEnrolled", "lastLoginAt", "createdAt", "version", "passwordChangeRequired",
                "tempPasswordExpiresAt", "self");
        assertThat(detail.get("name").asString()).isEqualTo("김겸직");
        assertThat(detail.get("email").asString()).isEqualTo(EMAIL);
        assertThat(detail.get("roles").valueStream().map(JsonNode::asString)).containsExactly("OPERATIONS", "CONTENT");
        assertThat(detail.get("active").asBoolean()).isTrue();
        assertThat(detail.get("otpEnrolled").asBoolean()).isFalse();
        assertThat(detail.get("passwordChangeRequired").asBoolean()).isTrue();
        assertThat(detail.get("lastLoginAt").isNull()).isTrue();
        assertThat(detail.get("self").asBoolean()).isFalse();

        Browser browser = new Browser();
        browser.expectStage(browser.login(EMAIL, tempPassword), "PASSWORD_CHANGE_REQUIRED");
        browser.expectStage(browser.changePassword(tempPassword, PASSWORD), "OTP_ENROLLMENT_REQUIRED");
        browser.enroll();
        JsonNode after = expectOk(admin.get(path(created.get("id").asLong())));
        assertThat(after.get("otpEnrolled").asBoolean()).isTrue();
        assertThat(after.get("tempPasswordExpiresAt").isNull()).isTrue();
        assertThat(after.get("lastLoginAt").asString()).isEqualTo("2026-12-24T12:00:00+09:00");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "\"SUPER_ADMIN\",\"OPERATIONS\"", "\"SUPER_ADMIN\",\"CONTENT\"", "\"HOST\"",
            "\"CONTENT\",\"CUSTOMER\""})
    void 허용하지_않는_역할_조합은_거절한다(String roles) throws Exception {
        assertThat(field(create("이름", EMAIL, roles))).isEqualTo("roles");

        long id = newAccount(EMAIL, Role.CONTENT).getId();
        assertThat(field(update(id, "이름", roles, 0))).isEqualTo("roles");
    }

    @Test
    void 이름은_50자까지다() throws Exception {
        assertThat(field(create("가".repeat(51), EMAIL, "\"CONTENT\""))).isEqualTo("name");
        assertThat(field(create("  ", EMAIL, "\"CONTENT\""))).isEqualTo("name");
        expectCreated(create("가".repeat(50), EMAIL, "\"CONTENT\""));
    }

    @Test
    void 이메일은_비활성_계정과도_겹칠_수_없다() throws Exception {
        newAccount(EMAIL, Role.CONTENT);
        jdbc.sql("update operator_account set active = false where email = ?").param(EMAIL).update();

        assertThat(field(create("이름", EMAIL, "\"CONTENT\""))).isEqualTo("email");
        assertThat(field(create("이름", "NEW@gachibook.EXAMPLE", "\"CONTENT\""))).isEqualTo("email");
        assertThat(field(create("이름", "이메일 아님", "\"CONTENT\""))).isEqualTo("email");
        assertThat(field(create("이름", "", "\"CONTENT\""))).isEqualTo("email");
    }

    @Test
    void 이름과_역할을_고치고_이메일은_바꾸지_않는다() throws Exception {
        long id = newAccount(EMAIL, Role.CONTENT).getId();

        JsonNode updated = expectOk(admin.put(path(id), """
                {"name":"새이름","roles":["OPERATIONS"],"version":0,"email":"other@gachibook.example"}"""));
        assertThat(updated.get("name").asString()).isEqualTo("새이름");
        assertThat(updated.get("roles").valueStream().map(JsonNode::asString)).containsExactly("OPERATIONS");
        assertThat(updated.get("email").asString()).isEqualTo(EMAIL);
        assertThat(updated.get("version").asLong()).isEqualTo(1);

        expectError(update(id, "또", "\"CONTENT\"", 0), 409, "CONFLICT_MODIFIED");
        expectOk(update(id, "또", "\"CONTENT\"", 1));
    }

    @Test
    void 역할을_바꿔도_로그인은_유지되고_다음_요청부터_적용된다() throws Exception {
        Browser browser = enrolled(EMAIL, Role.OPERATIONS, Role.CONTENT).browser();
        long id = idOf(EMAIL);
        long version = expectOk(admin.get(path(id))).get("version").asLong();
        expectOk(browser.get("/api/admin/probe/cms"));

        expectOk(update(id, "이름", "\"OPERATIONS\"", version));
        expectError(browser.get("/api/admin/probe/cms"), 403, "FORBIDDEN");
        expectOk(browser.get("/api/admin/probe/backoffice"));
    }

    @Test
    void 없는_계정은_404다() throws Exception {
        expectError(admin.get(path(999_999)), 404, "NOT_FOUND");
        expectError(update(999_999, "이름", "\"CONTENT\"", 0), 404, "NOT_FOUND");
        for (String action : new String[] {"password-reset", "otp-reset", "deactivate", "activate"}) {
            expectError(admin.post(path(999_999) + "/" + action, ""), 404, "NOT_FOUND");
        }
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"OPERATIONS", "CONTENT"})
    void 최고_관리자가_아니면_거절한다(Role role) throws Exception {
        Browser other = enrolled(EMAIL, role).browser();
        String me = path(idOf(EMAIL));

        expectError(other.get(OPERATORS), 403, "FORBIDDEN");
        expectError(other.get(me), 403, "FORBIDDEN");
        expectError(other.post(OPERATORS, body("이름", "x@gachibook.example", "\"CONTENT\"")), 403, "FORBIDDEN");
        expectError(other.put(me, "{\"name\":\"이름\",\"roles\":[\"SUPER_ADMIN\"],\"version\":1}"), 403, "FORBIDDEN");
        for (String action : new String[] {"password-reset", "otp-reset", "deactivate", "activate"}) {
            expectError(other.post(me + "/" + action, ""), 403, "FORBIDDEN");
        }
    }

    @Test
    void 로그인을_마치지_않으면_거절한다() throws Exception {
        newAccount(EMAIL, Role.SUPER_ADMIN);
        Browser browser = new Browser();
        browser.login(EMAIL, TEMP_PASSWORD);
        expectError(browser.get(OPERATORS), 401, "UNAUTHENTICATED");
    }

    @Test
    void CSRF_헤더가_없으면_거절한다() throws Exception {
        long id = newAccount(EMAIL, Role.CONTENT).getId();
        admin.withoutCsrf();

        expectError(create("이름", "x@gachibook.example", "\"CONTENT\""), 403, "CSRF_INVALID");
        expectError(update(id, "이름", "\"CONTENT\"", 0), 403, "CSRF_INVALID");
        for (String action : new String[] {"password-reset", "otp-reset", "deactivate", "activate"}) {
            expectError(admin.post(path(id) + "/" + action, ""), 403, "CSRF_INVALID");
        }
    }

    @Test
    void 기한_안의_임시_비밀번호만_로그인에_쓴다() throws Exception {
        String tempPassword = expectCreated(create("이름", EMAIL, "\"CONTENT\"")).get("tempPassword").asString();
        time.advance(Duration.ofHours(24));
        expectError(new Browser().login(EMAIL, tempPassword), 422, "OPERATOR_TEMP_PASSWORD_EXPIRED");
    }

    private HttpResponse<String> create(String name, String email, String roles) throws Exception {
        return admin.post(OPERATORS, body(name, email, roles));
    }

    private HttpResponse<String> update(long id, String name, String roles, long version) throws Exception {
        return admin.put(path(id), "{\"name\":\"%s\",\"roles\":[%s],\"version\":%d}".formatted(name, roles, version));
    }

    private static String body(String name, String email, String roles) {
        return "{\"name\":\"%s\",\"email\":\"%s\",\"roles\":[%s]}".formatted(name, email, roles);
    }

    private static String path(long id) {
        return OPERATORS + "/" + id;
    }

    private String field(HttpResponse<String> response) {
        return expectError(response, 400, "VALIDATION_FAILED").at("/fieldErrors/0/field").asString();
    }
}
