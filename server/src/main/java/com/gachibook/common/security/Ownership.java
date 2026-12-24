package com.gachibook.common.security;

import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;

/** 소유 확인 도구. 서비스에서 데이터를 읽은 뒤 부른다 */
public final class Ownership {

    private Ownership() {
    }

    /** 주인 확인. 001 FR-016에 따라 주인이 아니면 데이터가 없을 때와 같은 404 예외를 던진다 */
    public static void requireOwner(AuthenticatedPrincipal principal, PrincipalType ownerType, long ownerId) {
        if (principal.type() != ownerType || principal.id() != ownerId) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
    }
}
