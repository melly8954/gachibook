package com.gachibook.member.account;

import com.gachibook.common.security.AccountStatusReader;
import com.gachibook.common.security.PrincipalType;
import com.gachibook.common.security.Role;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Component;

/** 회원의 현재 역할. 활성 회원만 손님이고 나머지는 로그인하지 않은 것으로 본다 (004 data-model 1장) */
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

    // TODO: 활동 중이거나 정지된 호스트에게 HOST 역할 더하기 (specs/005-host-onboarding)
    @Override
    public Optional<Set<Role>> readRoles(long id) {
        return members.findById(id).filter(Member::isActive).map(member -> Set.of(Role.CUSTOMER));
    }
}
