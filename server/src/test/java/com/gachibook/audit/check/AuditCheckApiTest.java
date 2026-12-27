package com.gachibook.audit.check;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.support.AuditLogs;
import com.gachibook.support.AuditLogs.ActionLog;
import com.gachibook.support.ConcurrentRequests;
import com.gachibook.support.HostApiTestBase;
import java.net.http.HttpResponse;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 달마다 하는 점검의 표시 (012 FR-011, research R12). 지금은 2027-01-05 12:00 KST다 */
class AuditCheckApiTest extends HostApiTestBase {

    private static final String CHECKS = "/api/admin/audit-checks";

    private AuditLogs logs;
    private Staff root;

    @BeforeEach
    void clear() {
        logs = new AuditLogs(jdbc);
        logs.clear();
        root = staff(Role.SUPER_ADMIN);
    }

    // 다른 테스트가 넣는 옛 달과 겹치지 않게 함
    @AfterEach
    void leaveNothing() {
        logs.clear();
    }

    @Test
    void 기록이_없으면_점검할_달도_없다() throws Exception {
        assertThat(months()).isEmpty();
        expectInvalidMonth(check("2026-12", null));
    }

    @Test
    void 첫_기록이_있는_달부터_지난달까지_보인다() throws Exception {
        // 한국 시각으로 12월 1일 0시
        accessed("2026-11-30T15:00:00Z");
        assertThat(months()).containsExactly("2026-12");

        purged("2026-11-30T14:59:59Z");
        assertThat(months()).containsExactly("2026-12", "2026-11");

        acted("2024-01-01T00:00:00Z");
        assertThat(months()).hasSize(12).startsWith("2026-12").endsWith("2026-01");
    }

    @Test
    void 이번_달의_기록만_있으면_보이지_않는다() throws Exception {
        acted("2027-01-01T00:00:00Z");

        assertThat(months()).isEmpty();
    }

    @Test
    void 지난달을_표시하면_누가_언제_했는지_보이고_작업_기록이_남는다() throws Exception {
        accessed("2026-11-10T00:00:00Z");

        assertThat(expectCreated(check("2026-11", "  이상 없음 ")).isNull()).isTrue();

        List<JsonNode> months = expectOk(root.get(CHECKS)).get("months").valueStream().toList();
        assertThat(months.getFirst().propertyNames())
                .containsExactlyInAnyOrder("month", "checkedAt", "checkedBy", "memo");
        assertThat(months.getFirst().get("checkedAt").isNull()).isTrue();
        assertThat(months.getFirst().get("checkedBy").isNull()).isTrue();
        assertThat(months.getFirst().get("memo").isNull()).isTrue();
        assertThat(months.get(1).get("month").asString()).isEqualTo("2026-11");
        assertThat(months.get(1).get("checkedAt").asString()).isEqualTo("2027-01-05T12:00:00+09:00");
        assertThat(months.get(1).get("checkedBy").asString()).isEqualTo("김운영");
        assertThat(months.get(1).get("memo").asString()).isEqualTo("이상 없음");
        ActionLog log = logs.onlyActionOf(root.id());
        assertThat(log.action()).isEqualTo("AUDIT_CHECKED");
        assertThat(log.targetType()).isEqualTo("AUDIT_MONTH");
        assertThat(log.targetId()).isNull();
        assertThat(log.targetName()).isEqualTo("2026년 11월");
        assertThat(log.reason()).isEqualTo("이상 없음");
        assertThat(log.changes()).containsExactly("점검: - → 완료");
    }

    @Test
    void 메모는_선택이고_500자까지다() throws Exception {
        accessed("2026-10-10T00:00:00Z");

        expectCreated(check("2026-12", null));
        expectCreated(check("2026-11", "   "));
        assertThat(jdbc.sql("select count(*) from audit_check where memo is null").query(Integer.class).single())
                .isEqualTo(2);
        assertThat(expectError(check("2026-10", "가".repeat(501)), 400, "VALIDATION_FAILED").get("fieldErrors").get(0)
                .get("field").asString()).isEqualTo("memo");
        expectCreated(check("2026-10", "가".repeat(500)));
    }

    @Test
    void 보이지_않는_달은_표시할_수_없다() throws Exception {
        accessed("2026-11-10T00:00:00Z");

        for (String month : new String[] {"2027-01", "2027-02", "2026-10", null}) {
            expectInvalidMonth(check(month, null));
        }
        acted("2020-01-01T00:00:00Z");
        expectInvalidMonth(check("2025-12", null));

        assertThat(logs.actionsOf(root.id())).isEmpty();
        assertThat(count("audit_check")).isZero();
    }

    @Test
    void 이미_표시한_달은_다시_표시할_수_없다() throws Exception {
        accessed("2026-11-10T00:00:00Z");
        expectCreated(check("2026-12", "처음"));

        assertThat(expectError(check("2026-12", "다시"), 409, "ALREADY_PROCESSED").at("/details/currentStatus")
                .asString()).isEqualTo("CHECKED");

        assertThat(logs.actionsOf(root.id())).hasSize(1);
        assertThat(jdbc.sql("select memo from audit_check").query(String.class).list()).containsExactly("처음");
    }

    @Test
    void 둘이_동시에_표시하면_하나만_된다() throws Exception {
        accessed("2026-11-10T00:00:00Z");
        Staff other = staff(Role.SUPER_ADMIN);
        // CSRF 쿠키를 먼저 받아 둠
        root.get(CHECKS);
        other.get(CHECKS);

        List<HttpResponse<String>> responses = ConcurrentRequests.together(List.of(
                () -> check(root, "2026-12", null), () -> check(other, "2026-12", null)));

        assertThat(responses).extracting(HttpResponse::statusCode).containsExactlyInAnyOrder(201, 409);
        assertThat(logs.actionsOf(root.id()).size() + logs.actionsOf(other.id()).size()).isEqualTo(1);
    }

    @Test
    void 작업_기록을_남기지_못하면_표시하지_않는다() throws Exception {
        accessed("2026-11-10T00:00:00Z");

        logs.whileFailing("audit_log", () -> expectError(check("2026-12", null), 500, "TEMPORARY_ERROR"));

        assertThat(count("audit_check")).isZero();
    }

    private HttpResponse<String> check(String month, String memo) throws Exception {
        return check(root, month, memo);
    }

    private HttpResponse<String> check(Staff staff, String month, String memo) throws Exception {
        Map<String, Object> form = new HashMap<>();
        form.put("month", month);
        form.put("memo", memo);
        return staff.post(CHECKS, body(form));
    }

    private void expectInvalidMonth(HttpResponse<String> response) {
        assertThat(expectError(response, 400, "VALIDATION_FAILED").get("fieldErrors").get(0).get("field").asString())
                .isEqualTo("month");
    }

    private List<String> months() throws Exception {
        return expectOk(root.get(CHECKS)).get("months").valueStream().map(month -> month.get("month").asString())
                .toList();
    }

    private void acted(String at) {
        insert("""
                insert into audit_log (operator_id, operator_name, operator_email, action, target_type, target_name,
                                       changes, client_address, created_at)
                values (0, '김운영', 'a@gachibook.example', 'CATEGORY_REORDERED', 'CATEGORY', '전체', '[]', '::1', ?)""",
                at);
    }

    private void accessed(String at) {
        insert("""
                insert into access_log (kind, actor_type, operator_id, operator_name, operator_email, screen,
                                        subject_member_ids, conditions, client_address, created_at)
                values ('DETAIL', 'OPERATOR', 0, '김운영', 'a@gachibook.example', 'A-09', '{7}', '[]', '::1', ?)""", at);
    }

    private void purged(String at) {
        insert("""
                insert into purge_log (member_id, items, reason, processed_by, created_at)
                values (7, '["이름"]', '회원 탈퇴', '시스템', ?)""", at);
    }

    private void insert(String sql, String at) {
        jdbc.sql(sql).param(Timestamp.from(Instant.parse(at))).update();
    }
}
