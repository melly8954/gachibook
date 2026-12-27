package com.gachibook.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gachibook.support.MemberApiTestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DataAccessException;

/** 기록을 고치거나 지울 수 없게 하는 DB 규칙 (012 FR-007, data-model 5장) */
class AuditProtectionTest extends MemberApiTestBase {

    private static final String REJECTED = "운영 기록은 고치거나 지울 수 없음";

    private long memberId;

    @BeforeEach
    void member() {
        memberId = newMember(EMAIL).getId();
    }

    @ParameterizedTest
    @CsvSource({
            "audit_log, operator_name = '다른 이름'",
            "audit_log, created_at = created_at - interval '2 years'",
            "access_log, client_address = '10.0.0.1'",
            "purge_log, reason = '다른 사유'",
            "audit_check, memo = '다른 메모'"})
    void 고칠_수_없다(String table, String change) {
        long id = insert(table, "0 days");

        expectRejected("update " + table + " set " + change + " where id = " + id);
    }

    @ParameterizedTest
    @ValueSource(strings = {"audit_log", "access_log", "purge_log", "audit_check"})
    void 보관_기간_안의_기록은_지울_수_없고_지나면_지울_수_있다(String table) {
        expectRejected("delete from " + table + " where id = " + insert(table, "364 days"));

        assertThat(jdbc.sql("delete from " + table + " where id = ?").param(insert(table, "1 year 1 hour")).update())
                .isEqualTo(1);
    }

    @Test
    void 운영자_계정의_작업_기록은_3년이_지나야_지울_수_있다() {
        expectRejected("delete from audit_log where id = " + insertOperatorAction("2 years"));
        expectRejected("delete from audit_log where id = " + insertOperatorAction("1094 days"));

        assertThat(jdbc.sql("delete from audit_log where id = ?").param(insertOperatorAction("3 years 1 hour"))
                .update()).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"audit_log", "access_log", "purge_log", "audit_check"})
    void 한꺼번에_비울_수_없다(String table) {
        expectRejected("truncate " + table);
    }

    @Test
    void 지운_회원의_사유와_전후_값만_비울_수_있다() {
        long id = insert("audit_log", "0 days");
        String erase = "update audit_log set reason = null, changes = null where id = " + id;

        expectRejected(erase);
        withdraw();
        expectRejected(erase);

        eraseMember();
        expectRejected("update audit_log set reason = null, changes = null, operator_name = '다름' where id = " + id);
        expectRejected("update audit_log set reason = null, changes = null, member_id = null where id = " + id);
        expectRejected("update audit_log set reason = '고친 사유', changes = null where id = " + id);
        expectRejected("update audit_log set reason = null, changes = '[]' where id = " + id);
        assertThatCode(() -> jdbc.sql(erase).update()).doesNotThrowAnyException();
        assertThat(jdbc.sql("select reason is null and changes is null and operator_name = '김운영' from audit_log"
                + " where id = ?").param(id).query(Boolean.class).single()).isTrue();
    }

    @Test
    void 회원과_관계없는_기록은_비울_수_없다() {
        expectRejected("update audit_log set reason = null, changes = null where id = "
                + insertOperatorAction("0 days"));
    }

    private void expectRejected(String sql) {
        assertThatThrownBy(() -> jdbc.sql(sql).update()).isInstanceOf(DataAccessException.class)
                .hasStackTraceContaining(REJECTED);
    }

    // 삭제 규칙은 DB의 지금 시각과 비교하므로 테스트 시계가 아니라 now()에서 뺌
    private long insert(String table, String age) {
        String sql = switch (table) {
            case "audit_log" -> """
                    insert into audit_log (operator_id, operator_name, operator_email, action, target_type, target_id,
                                           member_id, reason, changes, client_address, created_at)
                    values (1, '김운영', 'a@gachibook.example', 'HOST_SUSPENDED', 'HOST', %1$d, %1$d, '사유',
                            '[{"label": "상태", "before": "활동 중", "after": "활동 정지"}]', '127.0.0.1', %2$s)""";
            case "access_log" -> """
                    insert into access_log (kind, actor_type, operator_id, operator_name, operator_email, screen,
                                            subject_member_ids, conditions, client_address, created_at)
                    values ('DETAIL', 'OPERATOR', 1, '김운영', 'a@gachibook.example', 'A-09', array[%1$d::bigint],
                            '[]', '127.0.0.1', %2$s)""";
            case "purge_log" -> """
                    insert into purge_log (member_id, items, reason, processed_by, created_at)
                    values (%1$d, '["이름"]', '회원 탈퇴', '시스템', %2$s)""";
            // 달이 고유하므로 쓰지 않은 옛 달을 씀
            case "audit_check" -> """
                    insert into audit_check (month, operator_id, operator_name, operator_email, memo, created_at)
                    values ((select coalesce(min(month), date '2000-01-01') - interval '1 month' from audit_check),
                            1, '김운영', 'a@gachibook.example', '메모', %2$s)""";
            default -> throw new IllegalArgumentException(table);
        };
        return insert(sql.formatted(memberId, "now() - interval '" + age + "'"));
    }

    private long insertOperatorAction(String age) {
        return insert("""
                insert into audit_log (operator_id, operator_name, operator_email, action, target_type, target_id,
                                       target_name, changes, client_address, created_at)
                values (1, '김운영', 'a@gachibook.example', 'OPERATOR_ACTIVATED', 'OPERATOR', 2, '이름 (b@x.example)',
                        '[]', '127.0.0.1', now() - interval '%s')""".formatted(age));
    }

    private long insert(String sql) {
        return jdbc.sql(sql + " returning id").query(Long.class).single();
    }

    private void withdraw() {
        jdbc.sql("update member set status = 'WITHDRAWING', withdrawn_at = now(), deletion_scheduled_at = now()"
                + " where id = ?").param(memberId).update();
    }

    private void eraseMember() {
        jdbc.sql("""
                update member set status = 'DELETED', deleted_at = now(), email = null, password_hash = null,
                                  name = null, phone = null
                 where id = ?""").param(memberId).update();
    }
}
