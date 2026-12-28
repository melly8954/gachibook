package com.gachibook.audit.admin;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.support.AuditLogs;
import com.gachibook.support.HostApiTestBase;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 파기 기록의 조회 (012 FR-010, audit-api 3장) */
class PurgeLogApiTest extends HostApiTestBase {

    private static final String LOGS = "/api/admin/purge-logs";

    private AuditLogs logs;
    private Staff root;

    // 조건이 없는 조회도 보므로 다른 테스트의 기록을 비움
    @BeforeEach
    void clear() {
        logs = new AuditLogs(jdbc);
        logs.clear();
        root = staff(Role.SUPER_ADMIN);
    }

    @Test
    void 지운_항목과_사유와_처리_주체가_최신순으로_보인다() throws Exception {
        purged(7, "2027-01-02T03:00:00Z");
        purged(8, "2027-01-03T03:00:00Z");

        JsonNode page = expectOk(root.get(LOGS));

        assertThat(page.get("totalElements").asInt()).isEqualTo(2);
        JsonNode row = page.get("items").get(0);
        assertThat(row.propertyNames()).containsExactlyInAnyOrder("id", "createdAt", "memberId", "items", "reason",
                "processedBy");
        assertThat(row.get("createdAt").asString()).isEqualTo("2027-01-03T12:00:00+09:00");
        assertThat(row.get("memberId").asLong()).isEqualTo(8);
        assertThat(row.get("items").valueStream().map(JsonNode::asString)).containsExactly("이름", "이메일");
        assertThat(row.get("reason").asString()).isEqualTo("회원 탈퇴");
        assertThat(row.get("processedBy").asString()).isEqualTo("시스템");
        assertThat(members("?sort=createdAt,asc")).containsExactly(7L, 8L);
        // 회원 번호로만 찾으므로 접근 기록에 남지 않음
        assertThat(logs.accessesOf(root.id())).isEmpty();
    }

    @Test
    void 기간과_회원_번호로_거른다() throws Exception {
        purged(1, "2027-01-01T14:59:59Z");
        purged(2, "2027-01-01T15:00:00Z");
        purged(3, "2027-01-03T14:59:59Z");
        purged(4, "2027-01-03T15:00:00Z");

        assertThat(members("?from=2027-01-02&to=2027-01-03")).containsExactly(3L, 2L);
        assertThat(members("?memberId=4")).containsExactly(4L);
        assertThat(members("?memberId=5")).isEmpty();
        expectError(root.get(LOGS + "?memberId=abc"), 400, "BAD_REQUEST");
        expectError(root.get(LOGS + "?sort=memberId,asc"), 400, "VALIDATION_FAILED");
    }

    private void purged(long memberId, String at) {
        jdbc.sql("""
                insert into purge_log (member_id, items, reason, processed_by, created_at)
                values (?, '["이름", "이메일"]', '회원 탈퇴', '시스템', ?::timestamptz)""").params(memberId, at).update();
    }

    private List<Long> members(String conditions) throws Exception {
        return expectOk(root.get(LOGS + conditions)).get("items").valueStream()
                .map(row -> row.get("memberId").asLong()).toList();
    }
}
