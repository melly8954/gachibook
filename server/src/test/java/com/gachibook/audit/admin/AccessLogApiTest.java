package com.gachibook.audit.admin;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.support.AuditLogs;
import com.gachibook.support.AuditLogs.AccessLog;
import com.gachibook.support.HostApiTestBase;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 접근 기록의 조회와, 이름으로 찾은 조회의 기록 (012 FR-009, FR-010, audit-api 2장, 6장) */
class AccessLogApiTest extends HostApiTestBase {

    private static final String LOGS = "/api/admin/access-logs";
    private static final Instant NOON = Instant.parse("2027-01-03T03:00:00Z");
    // 시험용 운영자가 차례로 받는 번호와 겹치지 않는 번호
    private static final long OPERATOR = 900_000_001;

    private AuditLogs logs;
    private Staff root;
    private long host;
    private long first;
    private long second;

    // 조건이 없는 조회도 보므로 다른 테스트의 기록을 비움
    @BeforeEach
    void people() throws Exception {
        logs = new AuditLogs(jdbc);
        logs.clear();
        approvedHost(EMAIL, "흙과 손");
        host = named(EMAIL, "박호스트");
        newMember("a@example.com");
        first = named("a@example.com", "이하나");
        newMember("b@example.com");
        second = named("b@example.com", "남궁두리");
        root = staff(Role.SUPER_ADMIN);
        logs.clear();
    }

    @Test
    void 운영자의_조회와_내려받기와_로그인이_최신순으로_보인다() throws Exception {
        operator("DETAIL", "A-09", "{" + first + "}", "[]", null, null, null, NOON);
        operator("EXPORT", "A-08", "{}", "[{\"label\": \"이름\", \"value\": \"이***\"}]", 3, true, "정산",
                NOON.plusSeconds(1));
        login("LOGIN_FAILURE", "none@gachibook.example", NOON.plusSeconds(2));

        JsonNode page = expectOk(root.get(LOGS));

        assertThat(page.get("totalElements").asInt()).isEqualTo(3);
        JsonNode failure = page.get("items").get(0);
        assertThat(failure.propertyNames()).containsExactlyInAnyOrder("id", "createdAt", "kind", "actorType",
                "operatorId", "operatorName", "operatorEmail", "loginEmail", "host", "screen", "subjects", "conditions",
                "resultCount", "original", "reason", "clientAddress");
        assertThat(failure.get("kind").asString()).isEqualTo("LOGIN_FAILURE");
        assertThat(failure.get("loginEmail").asString()).isEqualTo("none@gachibook.example");
        for (String empty : List.of("operatorId", "operatorName", "host", "screen", "resultCount", "original")) {
            assertThat(failure.get(empty).isNull()).as(empty).isTrue();
        }
        JsonNode export = page.get("items").get(1);
        assertThat(export.get("resultCount").asInt()).isEqualTo(3);
        assertThat(export.get("original").asBoolean()).isTrue();
        assertThat(export.get("reason").asString()).isEqualTo("정산");
        assertThat(export.get("conditions").get(0).get("label").asString()).isEqualTo("이름");
        assertThat(export.get("conditions").get(0).get("value").asString()).isEqualTo("이***");
        JsonNode detail = page.get("items").get(2);
        assertThat(detail.get("createdAt").asString()).isEqualTo("2027-01-03T12:00:00+09:00");
        assertThat(detail.get("screen").asString()).isEqualTo("A-09");
        assertThat(detail.get("operatorName").asString()).isEqualTo("김운영");
        assertThat(detail.get("subjects")).hasSize(1);
        assertThat(detail.get("subjects").get(0).get("memberId").asLong()).isEqualTo(first);
        assertThat(detail.get("subjects").get(0).get("name").asString()).isEqualTo("이하나");
    }

    @Test
    void 호스트의_조회는_본_호스트와_예약자가_보인다() throws Exception {
        byHost("LIST", "{" + second + "," + first + "}", NOON);

        JsonNode row = only("");

        assertThat(row.get("actorType").asString()).isEqualTo("HOST");
        assertThat(row.get("host").get("memberId").asLong()).isEqualTo(host);
        assertThat(row.get("host").get("activityName").asString()).isEqualTo("흙과 손");
        assertThat(row.get("subjects").valueStream().map(one -> one.get("name").asString()))
                .containsExactly("남궁두리", "이하나");
    }

    @Test
    void 조건마다_거른다() throws Exception {
        operator("DETAIL", "A-09", "{" + first + "}", "[]", null, null, null, NOON);
        byHost("DETAIL", "{" + second + "}", NOON.plusSeconds(1));
        login("LOGIN_SUCCESS", "a@gachibook.example", NOON.plusSeconds(2));

        assertThat(kinds("?actorType=HOST")).containsExactly("DETAIL");
        assertThat(kinds("?actorType=OPERATOR")).containsExactly("LOGIN_SUCCESS", "DETAIL");
        assertThat(kinds("?operatorId=" + OPERATOR)).containsExactly("LOGIN_SUCCESS", "DETAIL");
        assertThat(kinds("?operatorId=" + (OPERATOR + 1))).isEmpty();
        assertThat(only("?screen=H-08").get("actorType").asString()).isEqualTo("HOST");
        assertThat(kinds("?kind=LOGIN_SUCCESS")).containsExactly("LOGIN_SUCCESS");
        assertThat(kinds("?host=" + host)).containsExactly("DETAIL");
        assertThat(kinds("?host=" + first)).isEmpty();
        assertThat(only("?target=" + first).get("screen").asString()).isEqualTo("A-09");
        assertThat(kinds("?target=" + host)).isEmpty();
        assertThat(kinds("?target=" + "9".repeat(30))).isEmpty();
        assertThat(kinds("?sort=createdAt,asc")).containsExactly("DETAIL", "DETAIL", "LOGIN_SUCCESS");
        for (String invalid : List.of("?screen=A-99", "?kind=NONE", "?actorType=GUEST")) {
            expectError(root.get(LOGS + invalid), 400, "BAD_REQUEST");
        }
        expectError(root.get(LOGS + "?sort=kind,asc"), 400, "VALIDATION_FAILED");
        // 번호로만 찾으면 남지 않음
        assertThat(logs.accessesOf(root.id())).isEmpty();
    }

    @Test
    void 기간은_한국_날짜이고_양_끝을_포함한다() throws Exception {
        byHost("DETAIL", "{" + first + "}", Instant.parse("2027-01-01T14:59:59Z"));
        byHost("DETAIL", "{" + first + "}", Instant.parse("2027-01-01T15:00:00Z"));
        byHost("DETAIL", "{" + first + "}", Instant.parse("2027-01-03T14:59:59Z"));
        byHost("DETAIL", "{" + first + "}", Instant.parse("2027-01-03T15:00:00Z"));

        assertThat(rows("?from=2027-01-02&to=2027-01-03")).extracting(row -> row.get("createdAt").asString())
                .containsExactly("2027-01-03T23:59:59+09:00", "2027-01-02T00:00:00+09:00");
    }

    @Test
    void 이름과_활동명으로_찾고_그_조회도_기록으로_남는다() throws Exception {
        operator("DETAIL", "A-07", "{" + host + "}", "[]", null, null, null, NOON);
        byHost("DETAIL", "{" + second + "}", NOON.plusSeconds(1));

        assertThat(only("?target=" + encoded("흙과손")).get("screen").asString()).isEqualTo("A-07");
        assertThat(only("?target=" + encoded("남궁")).get("screen").asString()).isEqualTo("H-08");
        assertThat(only("?host=" + encoded("박호스트")).get("screen").asString()).isEqualTo("H-08");
        // 앞의 조회는 보이지만 방금 남긴 기록은 보이지 않음
        assertThat(rows("?screen=A-26&target=" + encoded("없는 사람"))).isEmpty();
        assertThat(rows("?screen=A-26")).hasSize(4);
        assertThat(expectOk(root.get("/api/admin/audit-logs?target=" + encoded("남궁두리"))).get("items")).isEmpty();
        expectOk(root.get("/api/admin/audit-logs?target=" + second));
        expectOk(root.get("/api/admin/audit-logs?target=" + encoded(" ")));

        List<AccessLog> found = logs.accessesOf(root.id());
        assertThat(found).extracting(AccessLog::kind).containsOnly("SEARCH");
        assertThat(found).extracting(AccessLog::screen).containsOnly("A-26");
        assertThat(found).extracting(AccessLog::conditions).containsExactly(List.of("대상 회원: 흙***"),
                List.of("대상 회원: 남***"), List.of("조회한 호스트: 박***"), List.of("대상 회원: 없***"),
                List.of("대상: 남***"));
    }

    @Test
    void 삭제_예정_시각이_지난_회원은_번호만_보이고_이름으로_찾을_수_없다() throws Exception {
        byHost("DETAIL", "{" + first + "}", NOON);
        for (long id : List.of(host, first)) {
            jdbc.sql("""
                    update member set status = 'WITHDRAWING', withdrawn_at = ?, deletion_scheduled_at = ?
                     where id = ?""").param(Timestamp.from(NOON)).param(Timestamp.from(time.instant().plusSeconds(1)))
                    .param(id).update();
        }
        assertThat(only("").get("subjects").get(0).get("name").asString()).isEqualTo("이하나");

        time.setTo(time.instant().plusSeconds(1));
        JsonNode row = only("");
        assertThat(row.get("subjects").get(0).get("memberId").asLong()).isEqualTo(first);
        assertThat(row.get("subjects").get(0).get("name").isNull()).isTrue();
        assertThat(row.get("host").get("memberId").asLong()).isEqualTo(host);
        assertThat(row.get("host").get("name").isNull()).isTrue();
        assertThat(row.get("host").get("activityName").isNull()).isTrue();
        assertThat(rows("?target=" + encoded("이하나"))).isEmpty();
        assertThat(rows("?host=" + encoded("흙과손"))).isEmpty();
        assertThat(rows("?target=" + first)).hasSize(1);
    }

    private long named(String email, String name) {
        long id = memberId(email);
        jdbc.sql("update member set name = ? where id = ?").param(name).param(id).update();
        return id;
    }

    private void operator(String kind, String screen, String subjects, String conditions, Integer count,
            Boolean original, String reason, Instant at) {
        jdbc.sql("""
                insert into access_log (kind, actor_type, operator_id, operator_name, operator_email, screen,
                                        subject_member_ids, conditions, result_count, original, reason,
                                        client_address, created_at)
                values (?, 'OPERATOR', ?, '김운영', 'a@gachibook.example', ?, ?::bigint[], ?::jsonb, ?::integer,
                        ?::boolean, ?::varchar, '::1', ?)""")
                .params(kind, OPERATOR, screen, subjects, conditions, count, original, reason,
                        Timestamp.from(at)).update();
    }

    private void byHost(String kind, String subjects, Instant at) {
        jdbc.sql("""
                insert into access_log (kind, actor_type, host_member_id, screen, subject_member_ids, conditions,
                                        client_address, created_at)
                values (?, 'HOST', ?, ?, ?::bigint[], '[]', '::1', ?)""")
                .params(kind, host, kind.equals("LIST") ? "H-07" : "H-08", subjects, Timestamp.from(at)).update();
    }

    private void login(String kind, String email, Instant at) {
        boolean success = kind.equals("LOGIN_SUCCESS");
        jdbc.sql("""
                insert into access_log (kind, actor_type, operator_id, operator_name, operator_email, login_email,
                                        subject_member_ids, conditions, client_address, created_at)
                values (?, 'OPERATOR', ?::bigint, ?::varchar, ?::varchar, ?, '{}', '[]', '::1', ?)""")
                .params(kind, success ? OPERATOR : null, success ? "김운영" : null, success ? email : null, email,
                        Timestamp.from(at)).update();
    }

    private List<JsonNode> rows(String conditions) throws Exception {
        return expectOk(root.get(LOGS + conditions)).get("items").valueStream().toList();
    }

    private JsonNode only(String conditions) throws Exception {
        List<JsonNode> rows = rows(conditions);
        assertThat(rows).hasSize(1);
        return rows.getFirst();
    }

    private List<String> kinds(String conditions) throws Exception {
        return rows(conditions).stream().map(row -> row.get("kind").asString()).toList();
    }

    private static String encoded(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
