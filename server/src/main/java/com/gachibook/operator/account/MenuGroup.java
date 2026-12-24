package com.gachibook.operator.account;

import com.gachibook.common.security.Role;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * 관리자 콘솔의 메뉴 묶음 (002 FR-001, data-model 4장)
 *
 * <p>메뉴를 보이는 데만 쓴다. 권한은 API마다 단 역할 표시가 확인한다.
 */
public enum MenuGroup {
    BACKOFFICE(Set.of(Role.SUPER_ADMIN, Role.OPERATIONS)),
    CMS(Set.of(Role.SUPER_ADMIN, Role.CONTENT)),
    SYSTEM(Set.of(Role.SUPER_ADMIN));

    private final Set<Role> roles;

    MenuGroup(Set<Role> roles) {
        this.roles = roles;
    }

    static List<MenuGroup> of(Collection<Role> owned) {
        return Stream.of(values()).filter(group -> !Collections.disjoint(group.roles, owned)).toList();
    }
}
