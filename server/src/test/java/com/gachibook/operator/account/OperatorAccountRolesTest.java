package com.gachibook.operator.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.gachibook.common.security.Role;
import com.gachibook.support.OperatorApiTestBase;
import java.time.Instant;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.dao.DataIntegrityViolationException;

class OperatorAccountRolesTest extends OperatorApiTestBase {

    @ParameterizedTest
    @MethodSource("deniedRoles")
    void 허용하지_않는_역할_조합은_거절한다(Set<Role> roles) {
        assertThatIllegalArgumentException().isThrownBy(() -> account(roles));
    }

    static Stream<Set<Role>> deniedRoles() {
        return Stream.of(Set.of(),
                Set.of(Role.SUPER_ADMIN, Role.OPERATIONS),
                Set.of(Role.SUPER_ADMIN, Role.CONTENT),
                Set.of(Role.SUPER_ADMIN, Role.OPERATIONS, Role.CONTENT),
                Set.of(Role.HOST),
                Set.of(Role.OPERATIONS, Role.CUSTOMER));
    }

    @ParameterizedTest
    @CsvSource({"false,false,false", "true,true,false", "true,false,true", "true,true,true"})
    void DB에_직접_넣어도_제약이_거절한다(boolean superAdmin, boolean operations, boolean content) {
        assertThatExceptionOfType(DataIntegrityViolationException.class).isThrownBy(() -> jdbc.sql("""
                insert into operator_account (name, email, password_hash, password_change_required, role_super_admin,
                    role_operations, role_content, active, session_epoch, version, created_at, updated_at)
                values ('이름', 'a@gachibook.example', 'x', false, ?, ?, ?, true, 0, 0, now(), now())""")
                .params(superAdmin, operations, content).update())
                .withMessageContaining("operator_account_roles");
    }

    @Test
    void 운영과_콘텐츠를_함께_맡을_수_있다() {
        long id = accounts.save(account(Set.of(Role.CONTENT, Role.OPERATIONS))).getId();

        OperatorAccount saved = accounts.findById(id).orElseThrow();
        assertThat(saved.getRoles()).containsExactly(Role.OPERATIONS, Role.CONTENT);
        assertThat(saved.getEmail()).isEqualTo("both@gachibook.example");
    }

    private static OperatorAccount account(Set<Role> roles) {
        return new OperatorAccount("김겸직", " Both@Gachibook.example ", roles, "hash", Instant.now());
    }
}
