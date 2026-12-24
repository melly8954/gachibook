package com.gachibook.common.security;

import static com.gachibook.common.security.PrincipalType.MEMBER;
import static com.gachibook.common.security.PrincipalType.OPERATOR;

import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.gachibook.support.ApiTestBase;
import com.gachibook.support.FakeAccountStatusReader.HostStatus;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class RoleAccessTest extends ApiTestBase {

    @ParameterizedTest
    @EnumSource(value = HostStatus.class, names = {"NONE", "LEFT"})
    void 호스트가_아니거나_그만두면_호스트_영역은_403이다(HostStatus status) throws Exception {
        members.putMember(1, status);

        expectError(get("/api/host/probe", cookie(MEMBER, 1)), 403, "FORBIDDEN");
        expectOk(get("/api/probe/me", cookie(MEMBER, 1)));
    }

    @ParameterizedTest
    @EnumSource(value = HostStatus.class, names = {"ACTIVE", "SUSPENDED"})
    void 활동_중이거나_정지된_호스트는_호스트_영역을_쓴다(HostStatus status) throws Exception {
        members.putMember(1, status);

        expectOk(get("/api/host/probe", cookie(MEMBER, 1)));
    }

    @Test
    void 메뉴에_없는_운영자_역할은_403이다() throws Exception {
        operators.put(1, Role.CONTENT);
        operators.put(2, Role.OPERATIONS);

        expectError(get("/api/admin/probe/operations", cookie(OPERATOR, 1)), 403, "FORBIDDEN");
        expectOk(get("/api/admin/probe/operations", cookie(OPERATOR, 2)));
    }

    @Test
    void 역할과_호스트_상태_변경은_다음_요청부터_적용된다() throws Exception {
        operators.put(1, Role.OPERATIONS);
        expectOk(get("/api/admin/probe/operations", cookie(OPERATOR, 1)));
        operators.put(1, Role.CONTENT);
        expectError(get("/api/admin/probe/operations", cookie(OPERATOR, 1)), 403, "FORBIDDEN");

        members.putMember(1, HostStatus.ACTIVE);
        expectOk(get("/api/host/probe", cookie(MEMBER, 1)));
        members.putMember(1, HostStatus.LEFT);
        expectError(get("/api/host/probe", cookie(MEMBER, 1)), 403, "FORBIDDEN");
    }

    @Test
    void 계정이_유효하지_않게_되면_다음_요청부터_401이다() throws Exception {
        members.putMember(1, HostStatus.ACTIVE);
        expectOk(get("/api/probe/me", cookie(MEMBER, 1)));
        members.remove(1);

        expectError(get("/api/probe/me", cookie(MEMBER, 1)), 401, "UNAUTHENTICATED");
    }

    @Test
    void 회원은_운영자_역할을_가질_수_없다() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new AuthenticatedPrincipal(MEMBER, 1, Set.of(Role.SUPER_ADMIN)));
    }
}
