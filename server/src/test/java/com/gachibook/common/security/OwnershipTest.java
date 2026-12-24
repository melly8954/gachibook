package com.gachibook.common.security;

import static com.gachibook.common.security.PrincipalType.MEMBER;
import static com.gachibook.common.security.PrincipalType.OPERATOR;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import com.gachibook.common.response.BusinessException;
import com.gachibook.support.ApiTestBase;
import com.gachibook.support.FakeAccountStatusReader.HostStatus;
import java.util.Set;
import org.junit.jupiter.api.Test;

class OwnershipTest extends ApiTestBase {

    @Test
    void 남의_데이터는_없는_데이터와_같은_404다() throws Exception {
        members.putMember(5, HostStatus.NONE);
        members.putMember(6, HostStatus.NONE);

        assertThat(expectOk(get("/api/probe/owned/100", cookie(MEMBER, 5))).asLong()).isEqualTo(100);
        var others = expectError(get("/api/probe/owned/100", cookie(MEMBER, 6)), 404, "NOT_FOUND");
        var missing = expectError(get("/api/probe/owned/999", cookie(MEMBER, 6)), 404, "NOT_FOUND");
        assertThat(others.get("message")).isEqualTo(missing.get("message"));
    }

    @Test
    void ID가_같아도_주체_종류가_다르면_주인이_아니다() {
        var operator = new AuthenticatedPrincipal(OPERATOR, 5, Set.of(Role.SUPER_ADMIN));

        assertThatExceptionOfType(BusinessException.class)
                .isThrownBy(() -> Ownership.requireOwner(operator, MEMBER, 5));
    }
}
