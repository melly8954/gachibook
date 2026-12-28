package com.gachibook.audit.job;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.AuditLogs;
import com.gachibook.support.MemberApiTestBase;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;

/** 보관 기간이 지난 기록의 자동 삭제 (012 FR-008, research R4). 기준은 DB의 지금 시각이다 */
class AuditCleanupJobTest extends MemberApiTestBase {

    @Autowired
    AuditCleanupJob job;

    @BeforeEach
    @AfterEach
    void clear() {
        new AuditLogs(jdbc).clear();
    }

    @ParameterizedTest
    @ValueSource(strings = {"audit_log", "access_log", "purge_log", "audit_check"})
    void 일_년이_지난_기록만_지운다(String table) {
        insert(table, "1 year 1 hour", 1);
        long kept = insert(table, "364 days", 1);

        job.run();

        assertThat(idsOf(table)).containsExactly(kept);
    }

    @Test
    void 운영자_계정의_작업_기록은_3년_동안_둔다() {
        insert("operator", "3 years 1 hour", 1);
        long kept = insert("operator", "2 years", 1);
        insert("audit_log", "2 years", 1);

        job.run();

        assertThat(idsOf("audit_log")).containsExactly(kept);
    }

    @Test
    void 천_건이_넘어도_한_번에_모두_지운다() {
        insert("access_log", "2 years", 2001);
        insert("audit_log", "2 years", 1000);

        job.run();

        assertThat(idsOf("access_log")).isEmpty();
        assertThat(idsOf("audit_log")).isEmpty();
    }

    @Test
    void 한_테이블이_실패해도_나머지는_지운다() {
        insert("audit_log", "2 years", 1);
        insert("purge_log", "2 years", 1);
        jdbc.sql("""
                create function fail_cleanup() returns trigger language plpgsql as $$
                begin raise exception '시험용 실패'; end $$""").update();
        jdbc.sql("""
                create trigger a_fail_cleanup before delete on audit_log
                for each row execute function fail_cleanup()""").update();
        try {
            job.run();
        } finally {
            jdbc.sql("drop trigger a_fail_cleanup on audit_log").update();
            jdbc.sql("drop function fail_cleanup").update();
        }

        assertThat(idsOf("audit_log")).hasSize(1);
        assertThat(idsOf("purge_log")).isEmpty();
    }

    private List<Long> idsOf(String table) {
        return jdbc.sql("select id from " + table + " order by id").query(Long.class).list();
    }

    /** @return 마지막에 넣은 행의 번호 */
    private long insert(String table, String age, int count) {
        String sql = switch (table) {
            case "audit_log" -> """
                    insert into audit_log (operator_id, operator_name, operator_email, action, target_type, target_id,
                                           target_name, changes, client_address, created_at)
                    select 1, '김운영', 'a@gachibook.example', 'CATEGORY_CREATED', 'CATEGORY', 1, '도예', '[]',
                           '127.0.0.1', %s""";
            case "operator" -> """
                    insert into audit_log (operator_id, operator_name, operator_email, action, target_type, target_id,
                                           target_name, changes, client_address, created_at)
                    select 1, '김운영', 'a@gachibook.example', 'OPERATOR_ACTIVATED', 'OPERATOR', 2, '이름', '[]',
                           '127.0.0.1', %s""";
            case "access_log" -> """
                    insert into access_log (kind, actor_type, operator_id, operator_name, operator_email, screen,
                                            subject_member_ids, conditions, client_address, created_at)
                    select 'DETAIL', 'OPERATOR', 1, '김운영', 'a@gachibook.example', 'A-09', array[1::bigint], '[]',
                           '127.0.0.1', %s""";
            case "purge_log" -> """
                    insert into purge_log (member_id, items, reason, processed_by, created_at)
                    select 1, '["이름"]', '회원 탈퇴', '시스템', %s""";
            case "audit_check" -> """
                    insert into audit_check (month, operator_id, operator_name, operator_email, created_at)
                    select (select coalesce(min(month), date '2000-01-01') - interval '1 month' from audit_check), 1,
                           '김운영', 'a@gachibook.example', %s""";
            default -> throw new IllegalArgumentException(table);
        };
        return jdbc.sql(sql.formatted("now() - interval '" + age + "'") + " from generate_series(1, " + count
                + ") returning id").query(Long.class).list().getLast();
    }
}
