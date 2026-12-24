package com.gachibook.member.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.PublicApi;
import com.gachibook.common.security.PublicApis;
import com.gachibook.support.MemberApiTestBase;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;

class MemberCsrfTest extends MemberApiTestBase {

    @Autowired
    PublicApis publicApis;

    @Test
    void 웹은_로그인하지_않았어도_CSRF_헤더가_있어야_한다() throws Exception {
        List<PublicApi> changes = publicApis.apis().stream()
                .filter(api -> api.pattern().startsWith(AUTH) && api.method() != HttpMethod.GET).toList();
        assertThat(changes).extracting(PublicApi::pattern).contains(AUTH + "email-codes", AUTH + "email-codes/verify",
                AUTH + "signup", AUTH + "login", AUTH + "refresh", AUTH + "logout");

        for (PublicApi api : changes) {
            expectError(sendJson(api.method().name(), api.pattern(), request -> request, "{}"), 403, "CSRF_INVALID");
            // 헤더 값이 다르면 앱으로 보지 않음
            expectError(sendJson(api.method().name(), api.pattern(),
                    request -> request.header("X-Client-Type", "WEB"), "{}"), 403, "CSRF_INVALID");
        }
    }

    @Test
    void 로그인한_웹도_CSRF_헤더가_없으면_막는다() throws Exception {
        newMember(EMAIL);
        Web web = new Web();
        expectOk(login(web, EMAIL, PASSWORD));

        Web forged = web.copy().withoutCsrf();
        expectError(forged.refresh(), 403, "CSRF_INVALID");
        expectError(forged.logout(), 403, "CSRF_INVALID");
        expectOk(web.me());
    }

    @Test
    void 앱이라고_꾸며도_쿠키로는_갱신되지_않는다() throws Exception {
        newMember(EMAIL);
        Web web = new Web();
        expectOk(login(web, EMAIL, PASSWORD));
        String cookies = "gb_member_access=%s; gb_member_refresh=%s".formatted(
                web.cookie("gb_member_access"), web.cookie("gb_member_refresh"));

        expectError(sendJson("POST", AUTH + "refresh",
                request -> request.header("X-Client-Type", "APP").header("Cookie", cookies), "{}"),
                401, "UNAUTHENTICATED");
        expectOk(sendJson("POST", AUTH + "logout",
                request -> request.header("X-Client-Type", "APP").header("Cookie", cookies), "{}"));
        // 쿠키의 로그인은 끝나지 않음
        expectOk(web.me());
    }
}
