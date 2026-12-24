package com.gachibook.common.security;

/** 역할 (001 data-model 1장) */
public enum Role {

    CUSTOMER(PrincipalType.MEMBER),
    HOST(PrincipalType.MEMBER),
    SUPER_ADMIN(PrincipalType.OPERATOR),
    OPERATIONS(PrincipalType.OPERATOR),
    CONTENT(PrincipalType.OPERATOR);

    private final PrincipalType principalType;

    Role(PrincipalType principalType) {
        this.principalType = principalType;
    }

    public PrincipalType principalType() {
        return principalType;
    }
}
