package com.gachibook.common.security;

import static com.gachibook.common.security.PrincipalType.MEMBER;
import static com.gachibook.common.security.PrincipalType.OPERATOR;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.ApiTestBase;
import com.gachibook.support.FakeAccountStatusReader.HostStatus;
import com.gachibook.support.TestAuthentication;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AreaAccessTest extends ApiTestBase {

    // 회원과 운영자의 ID가 같아도 섞이지 않는지 보기 위해 둘 다 5번
    @BeforeEach
    void accounts() {
        members.putMember(5, HostStatus.ACTIVE);
        operators.put(5, Role.SUPER_ADMIN);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/outside", "/none", "/actuator", "/actuator/info", "/actuator/env"})
    void 규칙에_없는_요청은_막는다(String path) throws Exception {
        expectError(get(path), 401, "UNAUTHENTICATED");
        expectError(get(path, cookie(MEMBER, 5)), 403, "FORBIDDEN");
        expectError(get(path, cookie(OPERATOR, 5)), 403, "FORBIDDEN");
    }

    @Test
    void 영역에_맞는_로그인은_받는다() throws Exception {
        assertThat(expectOk(get("/api/probe/me", cookie(MEMBER, 5))).asString()).isEqualTo("MEMBER-5");
        assertThat(expectOk(get("/api/host/probe", cookie(MEMBER, 5))).asString()).isEqualTo("MEMBER-5");
        assertThat(expectOk(get("/api/admin/probe", cookie(OPERATOR, 5))).asString()).isEqualTo("OPERATOR-5");
    }

    @Test
    void 비동기_응답도_같은_로그인으로_끝까지_처리한다() throws Exception {
        expectOk(get("/api/probe/async", cookie(MEMBER, 5)));
        expectError(get("/api/probe/async"), 401, "UNAUTHENTICATED");
    }

    @Test
    void 다른_영역의_로그인은_로그인하지_않은_것으로_본다() throws Exception {
        expectError(get("/api/admin/probe", cookie(MEMBER, 5)), 401, "UNAUTHENTICATED");
        expectError(get("/api/host/probe", cookie(OPERATOR, 5)), 401, "UNAUTHENTICATED");
        expectError(get("/api/probe/me", cookie(OPERATOR, 5)), 401, "UNAUTHENTICATED");
        expectError(get("/api/admin/probe", bearer(MEMBER, 5)), 401, "UNAUTHENTICATED");
        expectError(get("/api/host/probe", bearer(OPERATOR, 5)), 401, "UNAUTHENTICATED");
    }

    @Test
    void 토큰을_다른_주체의_쿠키에_넣어도_받지_않는다() throws Exception {
        String memberToken = TestAuthentication.token(MEMBER, 5);
        String operatorToken = TestAuthentication.token(OPERATOR, 5);

        expectError(get("/api/admin/probe", cookie(OPERATOR, memberToken)), 401, "UNAUTHENTICATED");
        expectError(get("/api/probe/me", cookie(MEMBER, operatorToken)), 401, "UNAUTHENTICATED");
        expectError(get("/api/host/probe", cookie(MEMBER, operatorToken)), 401, "UNAUTHENTICATED");
    }

    @Test
    void 두_로그인을_함께_가지면_영역마다_자기_로그인을_읽는다() throws Exception {
        String both = TestAuthentication.token(MEMBER, 5) + "; " + TestAuthentication.cookieName(OPERATOR) + "="
                + TestAuthentication.token(OPERATOR, 5);

        assertThat(expectOk(get("/api/probe/me", cookie(MEMBER, both))).asString()).isEqualTo("MEMBER-5");
        assertThat(expectOk(get("/api/admin/probe", cookie(MEMBER, both))).asString()).isEqualTo("OPERATOR-5");
    }
}
