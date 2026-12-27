package com.gachibook.audit.admin;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.support.HostApiTestBase;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 작업 기록의 조회 (012 FR-010, audit-api 1장, 4장) */
class AuditLogApiTest extends HostApiTestBase {

    private static final String LOGS = "/api/admin/audit-logs";
    private static final Instant NOON = Instant.parse("2027-01-03T03:00:00Z");

    private Staff root;
    private long operator;

    @BeforeEach
    void operator() {
        root = staff(Role.SUPER_ADMIN);
        operator = staff(Role.OPERATIONS).id();
    }

    @Test
    void 작업한_뒤_운영자와_대상과_함께_최신순으로_보인다() throws Exception {
        long member = hostNamed(EMAIL, "박호스트", "흙과손");
        Staff staff = staff(Role.OPERATIONS);
        expectNull(suspend(staff, member, "문의에 답하지 않음"));
        expectNull(release(staff, member));

        JsonNode page = expectOk(root.get(LOGS + "?operatorId=" + staff.id()));

        assertThat(page.get("totalElements").asInt()).isEqualTo(2);
        assertThat(actions(page)).containsExactly("HOST_RELEASED", "HOST_SUSPENDED");
        JsonNode row = page.get("items").get(1);
        assertThat(row.propertyNames()).containsExactlyInAnyOrder("id", "createdAt", "operatorId", "operatorName",
                "operatorEmail", "action", "targetType", "targetId", "targetName", "member", "reason", "erased",
                "clientAddress");
        assertThat(row.get("createdAt").asString()).isEqualTo("2027-01-05T12:00:00+09:00");
        assertThat(row.get("operatorName").asString()).isEqualTo("김운영");
        assertThat(row.get("targetType").asString()).isEqualTo("HOST");
        assertThat(row.get("targetName").isNull()).isTrue();
        assertThat(row.get("member").get("memberId").asLong()).isEqualTo(member);
        assertThat(row.get("member").get("name").asString()).isEqualTo("박호스트");
        assertThat(row.get("member").get("activityName").asString()).isEqualTo("흙과손");
        assertThat(row.get("reason").asString()).isEqualTo("문의에 답하지 않음");
        assertThat(row.get("erased").asBoolean()).isFalse();
    }

    @Test
    void 전후_값은_따로_읽는다() throws Exception {
        long id = insert("CATEGORY_UPDATED", "CATEGORY", 1L, "공예", null, NOON);

        JsonNode changes = expectOk(root.get(LOGS + "/" + id + "/changes"));

        assertThat(changes.get("erased").asBoolean()).isFalse();
        assertThat(changes.get("changes")).hasSize(1);
        JsonNode change = changes.get("changes").get(0);
        assertThat(change.get("label").asString()).isEqualTo("이름");
        assertThat(change.get("before").isNull()).isTrue();
        assertThat(change.get("after").asString()).isEqualTo("값");
        expectError(root.get(LOGS + "/0/changes"), 404, "NOT_FOUND");
    }

    @Test
    void 기간은_한국_날짜이고_양_끝을_포함한다() throws Exception {
        insert("CATEGORY_CREATED", "CATEGORY", 1L, "전날 끝", null, Instant.parse("2027-01-01T14:59:59Z"));
        insert("CATEGORY_CREATED", "CATEGORY", 1L, "첫날 시작", null, Instant.parse("2027-01-01T15:00:00Z"));
        insert("CATEGORY_CREATED", "CATEGORY", 1L, "끝날 끝", null, Instant.parse("2027-01-03T14:59:59Z"));
        insert("CATEGORY_CREATED", "CATEGORY", 1L, "다음날 시작", null, Instant.parse("2027-01-03T15:00:00Z"));

        assertThat(names("&from=2027-01-02&to=2027-01-03")).containsExactly("끝날 끝", "첫날 시작");
        assertThat(names("&from=2027-01-04")).containsExactly("다음날 시작");
        assertThat(names("&to=2027-01-01")).containsExactly("전날 끝");
        assertThat(names("")).hasSize(4);
        assertThat(names("&sort=createdAt,asc")).startsWith("전날 끝");
    }

    @Test
    void 작업_종류와_운영자로_거른다() throws Exception {
        insert("CATEGORY_CREATED", "CATEGORY", 1L, "등록", null, NOON);
        insert("CATEGORY_DELETED", "CATEGORY", 1L, "삭제", null, NOON);
        long mine = operator;
        operator = staff(Role.CONTENT).id();
        insert("CATEGORY_DELETED", "CATEGORY", 1L, "다른 운영자", null, NOON);
        operator = mine;

        assertThat(names("&action=CATEGORY_DELETED")).containsExactly("삭제");
        // 시각이 같으면 나중에 남긴 것이 먼저
        assertThat(names("")).containsExactly("삭제", "등록");
        expectError(root.get(LOGS + "?action=NONE"), 400, "BAD_REQUEST");
    }

    @Test
    void 대상의_번호와_이름으로_찾는다() throws Exception {
        long member = hostNamed(EMAIL, "박호스트", "흙과 손");
        insert("HOST_RELEASED", "HOST", member, null, member, NOON);
        insert("PROGRAM_HIDDEN", "PROGRAM", 12L, "물레 100% 체험", member, NOON);
        insert("CATEGORY_CREATED", "CATEGORY", 1L, "공예 " + member, null, NOON);
        insert("CATEGORY_CREATED", "CATEGORY", member, "번호만 같은 카테고리", null, NOON);

        // 글로 찾으면 호스트의 이름과 활동명, 기록한 대상 이름
        assertThat(types("&target=" + encoded("박호"))).containsExactly("PROGRAM", "HOST");
        assertThat(types("&target=" + encoded("흙과손"))).containsExactly("PROGRAM", "HOST");
        assertThat(names("&target=" + encoded(" 100% "))).containsExactly("물레 100% 체험");
        assertThat(names("&target=" + encoded("물%체험"))).isEmpty();
        // 숫자이면 회원 번호가 같거나 대상 이름에 든 것
        assertThat(types("&target=" + member)).containsExactly("CATEGORY", "PROGRAM", "HOST");
        assertThat(types("&target=" + "9".repeat(30))).isEmpty();
        assertThat(types("&target=" + encoded("  "))).hasSize(4);
    }

    @Test
    void 삭제_예정_시각이_지난_회원은_번호만_보이고_이름으로_찾을_수_없다() throws Exception {
        long member = hostNamed(EMAIL, "박호스트", "흙과손");
        insert("HOST_RELEASED", "HOST", member, null, member, NOON);
        jdbc.sql("""
                update member set status = 'WITHDRAWING', withdrawn_at = ?, deletion_scheduled_at = ?
                 where id = ?""").param(Timestamp.from(NOON)).param(Timestamp.from(time.instant().plusSeconds(1)))
                .param(member).update();

        assertThat(only("").get("member").get("name").asString()).isEqualTo("박호스트");

        time.setTo(time.instant().plusSeconds(1));
        JsonNode shown = only("").get("member");
        assertThat(shown.get("memberId").asLong()).isEqualTo(member);
        assertThat(shown.get("name").isNull()).isTrue();
        assertThat(shown.get("activityName").isNull()).isTrue();
        assertThat(types("&target=" + encoded("박호스트"))).isEmpty();
        assertThat(types("&target=" + encoded("흙과손"))).isEmpty();
        assertThat(types("&target=" + member)).containsExactly("HOST");
    }

    @Test
    void 비운_기록은_비웠다고_알린다() throws Exception {
        long member = newMember(EMAIL).getId();
        long id = insert("HOST_RELEASED", "HOST", member, null, member, NOON);
        jdbc.sql("""
                update member set status = 'DELETED', withdrawn_at = now(), deletion_scheduled_at = now(),
                                  deleted_at = now(), email = null, password_hash = null,
                                  name = null, phone = null where id = ?""").param(member).update();
        jdbc.sql("update audit_log set reason = null, changes = null where id = ?").param(id).update();

        JsonNode row = only("");
        assertThat(row.get("erased").asBoolean()).isTrue();
        assertThat(row.get("reason").isNull()).isTrue();
        JsonNode changes = expectOk(root.get(LOGS + "/" + id + "/changes"));
        assertThat(changes.get("erased").asBoolean()).isTrue();
        assertThat(changes.get("changes")).isEmpty();
    }

    @Test
    void 쪽을_나누고_잘못된_조건은_거절한다() throws Exception {
        for (int i = 1; i <= 11; i++) {
            insert("CATEGORY_CREATED", "CATEGORY", 1L, "카테고리" + i, null, NOON.plusSeconds(i));
        }

        JsonNode second = expectOk(root.get(LOGS + "?page=2&operatorId=" + operator));

        assertThat(second.get("totalElements").asInt()).isEqualTo(11);
        assertThat(second.get("totalPages").asInt()).isEqualTo(2);
        assertThat(second.get("items")).hasSize(1);
        assertThat(second.get("items").get(0).get("targetName").asString()).isEqualTo("카테고리1");
        expectError(root.get(LOGS + "?sort=action,asc"), 400, "VALIDATION_FAILED");
        expectError(root.get(LOGS + "?size=30"), 400, "VALIDATION_FAILED");
        expectError(root.get(LOGS + "?from=2027-13-01"), 400, "BAD_REQUEST");
    }

    @Test
    void 조건에서_고를_운영자는_이름순이고_비활성도_있다() throws Exception {
        long last = staff(Role.CONTENT).id();
        jdbc.sql("update operator_account set name = '하운영', active = false where id = ?").param(last).update();
        jdbc.sql("update operator_account set name = '가운영' where id = ?").param(operator).update();

        List<JsonNode> options = expectOk(root.get(LOGS + "/filter-options")).get("operators").valueStream().toList();

        assertThat(options).extracting(option -> option.get("name").asString())
                .containsExactly("가운영", "김운영", "하운영");
        assertThat(options).extracting(option -> option.get("active").asBoolean())
                .containsExactly(true, true, false);
        assertThat(options.getLast().get("id").asLong()).isEqualTo(last);
        assertThat(options.getLast().get("email").asString()).endsWith("@gachibook.example");
    }

    private long hostNamed(String email, String name, String activityName) throws Exception {
        approvedHost(email, activityName);
        long id = memberId(email);
        jdbc.sql("update member set name = ? where id = ?").param(name).param(id).update();
        return id;
    }

    private long insert(String action, String targetType, Long targetId, String targetName, Long memberId,
            Instant at) {
        return jdbc.sql("""
                insert into audit_log (operator_id, operator_name, operator_email, action, target_type, target_id,
                                       target_name, member_id, changes, client_address, created_at)
                values (:operator, '김운영', 'a@gachibook.example', :action, :type, :target, :name, :member,
                        '[{"label": "이름", "before": null, "after": "값"}]', '127.0.0.1', :at) returning id""")
                .param("operator", operator).param("action", action).param("type", targetType)
                .param("target", targetId).param("name", targetName, java.sql.Types.VARCHAR)
                .param("member", memberId, java.sql.Types.BIGINT).param("at", Timestamp.from(at))
                .query(Long.class).single();
    }

    private List<JsonNode> rows(String conditions) throws Exception {
        return expectOk(root.get(LOGS + "?operatorId=" + operator + conditions)).get("items").valueStream().toList();
    }

    private JsonNode only(String conditions) throws Exception {
        List<JsonNode> rows = rows(conditions);
        assertThat(rows).hasSize(1);
        return rows.getFirst();
    }

    private List<String> names(String conditions) throws Exception {
        return rows(conditions).stream().map(row -> row.get("targetName").asString()).toList();
    }

    private List<String> types(String conditions) throws Exception {
        return rows(conditions).stream().map(row -> row.get("targetType").asString()).toList();
    }

    private static List<String> actions(JsonNode page) {
        return page.get("items").valueStream().map(row -> row.get("action").asString()).toList();
    }

    private static String encoded(String value) {
        return java.net.URLEncoder.encode(value, java.nio.charset.StandardCharsets.UTF_8);
    }
}
