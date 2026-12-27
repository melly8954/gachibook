package com.gachibook.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Array;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * 운영 기록을 확인하는 도구 (012 data-model 5장)
 *
 * <p>기록은 지울 수 없어 다른 테스트의 것이 함께 있다. 테스트마다 새로 만든 운영자의 번호로 걸러 본다.
 */
public final class AuditLogs {

    private static final List<String> TABLES = List.of("audit_log", "access_log", "purge_log", "audit_check");

    /** @param changes {@code 이름: 전 → 후}. 없는 값은 {@code -}이고, 비운 기록이면 null */
    public record ActionLog(long id, String operatorName, String operatorEmail, String action, String targetType,
            Long targetId, String targetName, Long memberId, String reason, List<String> changes,
            String clientAddress, Instant createdAt) {
    }

    /** @param conditions {@code 항목: 값} */
    public record AccessLog(long id, String kind, String actorType, Long operatorId, String operatorName,
            String operatorEmail, String loginEmail, Long hostMemberId, String screen, List<Long> subjects,
            List<String> conditions, Integer resultCount, Boolean original, String reason, String clientAddress,
            Instant createdAt) {
    }

    @FunctionalInterface
    public interface Task {

        void run() throws Exception;
    }

    private final JdbcClient jdbc;

    public AuditLogs(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** 그 운영자의 작업 기록. 남긴 순서다 */
    public List<ActionLog> actionsOf(long operatorId) {
        return jdbc.sql("""
                select *, case when changes is not null then array(
                           select concat(c ->> 'label', ': ', coalesce(c ->> 'before', '-'), ' → ',
                                         coalesce(c ->> 'after', '-'))
                             from jsonb_array_elements(changes) with ordinality as t (c, n) order by n) end as texts
                  from audit_log where operator_id = ? order by id""").param(operatorId)
                .query((row, number) -> new ActionLog(row.getLong("id"), row.getString("operator_name"),
                        row.getString("operator_email"), row.getString("action"), row.getString("target_type"),
                        row.getObject("target_id", Long.class), row.getString("target_name"),
                        row.getObject("member_id", Long.class), row.getString("reason"), texts(row.getArray("texts")),
                        row.getString("client_address"), row.getTimestamp("created_at").toInstant())).list();
    }

    /** 그 운영자의 하나뿐인 작업 기록 */
    public ActionLog onlyActionOf(long operatorId) {
        List<ActionLog> logs = actionsOf(operatorId);
        assertThat(logs).hasSize(1);
        return logs.getFirst();
    }

    /** 그 운영자가 가장 나중에 남긴 작업 기록 */
    public ActionLog lastActionOf(long operatorId) {
        return actionsOf(operatorId).getLast();
    }

    /** 그 운영자의 접근 기록. 남긴 순서다 */
    public List<AccessLog> accessesOf(long operatorId) {
        return accesses("operator_id = ?", operatorId);
    }

    /** 그 호스트의 접근 기록 */
    public List<AccessLog> accessesOfHost(long memberId) {
        return accesses("host_member_id = ?", memberId);
    }

    /** 그 이메일의 로그인 기록 */
    public List<AccessLog> loginsOf(String email) {
        return accesses("login_email = ?", email);
    }

    private List<AccessLog> accesses(String where, Object value) {
        return jdbc.sql("""
                select *, array(select concat(c ->> 'label', ': ', c ->> 'value')
                                  from jsonb_array_elements(conditions) with ordinality as t (c, n) order by n) as texts
                  from access_log where %s order by id""".formatted(where)).param(value)
                .query((row, number) -> new AccessLog(row.getLong("id"), row.getString("kind"),
                        row.getString("actor_type"), row.getObject("operator_id", Long.class),
                        row.getString("operator_name"), row.getString("operator_email"),
                        row.getString("login_email"), row.getObject("host_member_id", Long.class),
                        row.getString("screen"),
                        List.of((Long[]) row.getArray("subject_member_ids").getArray()), texts(row.getArray("texts")),
                        row.getObject("result_count", Integer.class), row.getObject("original", Boolean.class),
                        row.getString("reason"), row.getString("client_address"),
                        row.getTimestamp("created_at").toInstant())).list();
    }

    private static List<String> texts(Array array) throws SQLException {
        return array == null ? null : Stream.of((String[]) array.getArray()).toList();
    }

    /** 그 테이블에 저장할 수 없는 동안 실행 */
    public void whileFailing(String table, Task task) throws Exception {
        jdbc.sql("alter table " + table + " add constraint audit_test_failure check (false) not valid").update();
        try {
            task.run();
        } finally {
            jdbc.sql("alter table " + table + " drop constraint audit_test_failure").update();
        }
    }

    /** 네 테이블을 비움. 달마다 하나뿐인 점검과 가장 오래된 기록을 보는 테스트만 쓴다 */
    public void clear() {
        // 여러 문장을 한 번에 보내면 한 트랜잭션이라, 트리거가 꺼진 채로 남지 않음
        jdbc.sql(String.join(";", TABLES.stream().flatMap(table -> Stream.of(
                "alter table " + table + " disable trigger user", "truncate " + table,
                "alter table " + table + " enable trigger user")).toList())).update();
    }
}
