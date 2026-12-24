package com.gachibook.member.account;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.MemberApiTestBase;
import java.net.http.HttpResponse;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class MyInfoApiTest extends MemberApiTestBase {

    private final Web web = new Web();

    @BeforeEach
    void loggedIn() throws Exception {
        newMember(EMAIL);
        expectOk(login(web, EMAIL, PASSWORD));
    }

    @Test
    void 이름과_연락처를_고친다() throws Exception {
        JsonNode updated = expectOk(update(" 이가치 ", "011-123-4567", 0));

        assertThat(updated.get("name").asString()).isEqualTo("이가치");
        assertThat(updated.get("phone").asString()).isEqualTo("0111234567");
        assertThat(updated.get("version").asLong()).isEqualTo(1);
        assertThat(expectOk(web.me())).isEqualTo(updated);
    }

    @Test
    void 먼저_바뀐_정보를_덮어쓰지_않는다() throws Exception {
        expectOk(update("이가치", "01012345678", 0));

        expectError(update("박가치", "01012345678", 0), 409, "CONFLICT_MODIFIED");

        assertThat(expectOk(web.me()).get("name").asString()).isEqualTo("이가치");
    }

    @Test
    void 이메일은_바꿀_수_없다() throws Exception {
        Map<String, Object> form = form("이가치", "01012345678", 0);
        form.put("email", "other@example.com");

        assertThat(expectOk(web.put(ME, body(form))).get("email").asString()).isEqualTo(EMAIL);
    }

    @Test
    void 비밀번호를_바꾼_응답의_버전으로_이어서_고칠_수_있다() throws Exception {
        long version = expectOk(changePassword(web, PASSWORD, NEW_PASSWORD)).get("version").asLong();

        expectOk(update("이가치", "01012345678", version));
    }

    @Test
    void 형식이_틀리면_받지_않는다() throws Exception {
        expectInvalid("name", update("", "01012345678", 0));
        expectInvalid("name", update("가".repeat(51), "01012345678", 0));
        expectInvalid("phone", update("이가치", "02-123-4567", 0));
        Map<String, Object> noVersion = form("이가치", "01012345678", 0);
        noVersion.remove("version");
        expectInvalid("version", web.put(ME, body(noVersion)));
    }

    @Test
    void 로그인과_CSRF_헤더가_있어야_한다() throws Exception {
        String form = body(form("이가치", "01012345678", 0));

        expectError(new App().put(ME, form), 401, "UNAUTHENTICATED");
        expectError(web.copy().withoutCsrf().put(ME, form), 403, "CSRF_INVALID");
    }

    private HttpResponse<String> update(String name, String phone, long version) throws Exception {
        return web.put(ME, body(form(name, phone, version)));
    }

    private static Map<String, Object> form(String name, String phone, long version) {
        return new HashMap<>(Map.of("name", name, "phone", phone, "version", version));
    }

    private void expectInvalid(String field, HttpResponse<String> response) {
        assertThat(expectError(response, 400, "VALIDATION_FAILED").at("/fieldErrors/0/field").asString())
                .isEqualTo(field);
    }
}
