package com.gachibook.common.security;

import java.util.Optional;
import java.util.Set;

/**
 * 역할과 계정 상태를 읽는 인터페이스
 *
 * <p>요청마다 부른다. 역할 변경, 비활성화, 호스트 정지가 다음 요청부터 적용되어야 하므로 DB의 현재 값을 돌려준다(001 research R5).
 * 주체 종류마다 구현이 하나씩 있어야 한다. 운영자는 002가, 회원은 004가 만들고, 회원의 호스트 상태는 005가 회원 구현에 더한다.
 */
public interface AccountStatusReader {

    PrincipalType principalType();

    /** 현재 역할 조회. 계정이 없거나 유효하지 않으면(비활성화, 탈퇴 등) 빈 값 */
    Optional<Set<Role>> readRoles(long id);
}
