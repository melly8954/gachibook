package com.gachibook.operator.account;

import com.gachibook.common.security.AccountStatusReader;
import com.gachibook.common.security.PrincipalType;
import com.gachibook.common.security.Role;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Component;

/** 운영자의 현재 역할과 활성 여부 */
@Component
public class OperatorAccountStatusReader implements AccountStatusReader {

    private final OperatorAccountRepository accounts;

    public OperatorAccountStatusReader(OperatorAccountRepository accounts) {
        this.accounts = accounts;
    }

    @Override
    public PrincipalType principalType() {
        return PrincipalType.OPERATOR;
    }

    @Override
    public Optional<Set<Role>> readRoles(long id) {
        return accounts.findById(id).filter(OperatorAccount::isActive).map(account -> Set.copyOf(account.getRoles()));
    }
}
