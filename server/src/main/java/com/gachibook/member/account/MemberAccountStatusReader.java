package com.gachibook.member.account;

import com.gachibook.common.security.AccountStatusReader;
import com.gachibook.common.security.PrincipalType;
import com.gachibook.common.security.Role;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * 회원의 현재 역할. 활성 회원만 손님이고 나머지는 로그인하지 않은 것으로 본다 (004 data-model 1장)
 *
 * <p>활동 중이거나 정지된 호스트는 호스트 역할도 가진다(005 research R5).
 */
@Component
public class MemberAccountStatusReader implements AccountStatusReader {

    private final MemberRepository members;

    public MemberAccountStatusReader(MemberRepository members) {
        this.members = members;
    }

    @Override
    public PrincipalType principalType() {
        return PrincipalType.MEMBER;
    }

    @Override
    public Optional<Set<Role>> readRoles(long id) {
        return members.findActiveIsHost(id)
                .map(host -> host ? Set.of(Role.CUSTOMER, Role.HOST) : Set.of(Role.CUSTOMER));
    }
}
