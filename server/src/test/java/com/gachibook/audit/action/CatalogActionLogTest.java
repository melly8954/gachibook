package com.gachibook.audit.action;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.support.AuditLogs;
import com.gachibook.support.AuditLogs.ActionLog;
import com.gachibook.support.HostApiTestBase;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 카테고리, 약관, 가격 구간의 작업 기록 (012 FR-001) */
class CatalogActionLogTest extends HostApiTestBase {

    private static final String CATEGORIES = "/api/admin/categories";
    private static final String RANGES = "/api/admin/price-ranges";
    private static final String TERMS = "/api/admin/terms";

    private AuditLogs logs;
    private Staff staff;

    @BeforeEach
    void operator() {
        logs = new AuditLogs(jdbc);
        staff = staff(Role.CONTENT);
        resetCatalog();
    }

    // 같은 DB를 쓰는 다른 테스트가 처음 데이터를 쓰므로 되돌림
    @AfterEach
    void resetCatalog() {
        jdbc.sql("delete from category where name like '기록-%'").update();
        jdbc.sql("delete from terms_version where version_no > 1").update();
        jdbc.sql("truncate price_range").update();
        jdbc.sql("""
                insert into price_range (lower_bound, upper_bound, display_order, version, created_at, updated_at)
                values (0, 1, 1, 0, now(), now()), (1, 30000, 2, 0, now(), now()), (30000, 50000, 3, 0, now(), now()),
                       (50000, 100000, 4, 0, now(), now()), (100000, null, 5, 0, now(), now())""").update();
    }

    @Test
    void 카테고리의_등록과_수정과_삭제를_남긴다() throws Exception {
        JsonNode created = expectCreated(staff.post(CATEGORIES, body(Map.of("name", "기록-도예", "icon", "AMPHORA"))));
        long id = created.get("id").asLong();
        expect("CATEGORY_CREATED", id, "기록-도예", "이름: - → 기록-도예", "아이콘: - → 항아리", "숨김: - → 아니요");

        JsonNode hidden = expectOk(updateCategory(id, "기록-도자기", "AMPHORA", true, created));
        // 숨김은 수정으로 남음
        expect("CATEGORY_UPDATED", id, "기록-도자기", "이름: 기록-도예 → 기록-도자기", "숨김: 아니요 → 예");

        JsonNode same = expectOk(updateCategory(id, "기록-도자기", "AMPHORA", true, hidden));
        expect("CATEGORY_UPDATED", id, "기록-도자기");

        expectOk(staff.delete(CATEGORIES + "/" + id + "?version=" + same.get("version").asLong()));
        expect("CATEGORY_DELETED", id, "기록-도자기", "이름: 기록-도자기 → -", "아이콘: 항아리 → -", "숨김: 예 → -");
        assertThat(logs.actionsOf(staff.id())).hasSize(4);
    }

    @Test
    void 카테고리의_순서_바꾸기는_기록_하나다() throws Exception {
        List<JsonNode> items = expectOk(staff.get(CATEGORIES)).get("items").valueStream().toList();
        String before = items.stream().map(item -> item.get("name").asString()).collect(Collectors.joining(", "));
        String after = items.reversed().stream().map(item -> item.get("name").asString())
                .collect(Collectors.joining(", "));

        expectOk(staff.put(CATEGORIES + "/order", order(items.reversed())));

        expectOnly("CATEGORY_REORDERED", null, "전체", "순서: " + before + " → " + after);
        expectOk(staff.put(CATEGORIES + "/order",
                order(items.stream().map(item -> find(CATEGORIES, item.get("id").asLong())).toList())));
    }

    @Test
    void 가격_구간의_처리를_남긴다() throws Exception {
        JsonNode last = range(100000);
        expectOk(staff.put(RANGES + "/" + last.get("id").asLong(), range(100000, 200000, last)));
        expect("PRICE_RANGE_UPDATED", last.get("id").asLong(), "100,000원 이상 200,000원 미만", "상한: 없음 → 200,000원");

        expectCreated(staff.post(RANGES, "{\"lowerBound\":200000,\"upperBound\":null}"));
        long id = range(200000).get("id").asLong();
        expect("PRICE_RANGE_CREATED", id, "200,000원 이상", "하한: - → 200,000원", "상한: - → 없음");

        List<JsonNode> items = expectOk(staff.get(RANGES)).get("items").valueStream().toList();
        expectOk(staff.put(RANGES + "/order", order(items.reversed())));
        List<String> names = List.of("0원 이상 1원 미만", "1원 이상 30,000원 미만", "30,000원 이상 50,000원 미만",
                "50,000원 이상 100,000원 미만", "100,000원 이상 200,000원 미만", "200,000원 이상");
        expect("PRICE_RANGE_REORDERED", null, "전체",
                "순서: " + String.join(", ", names) + " → " + String.join(", ", names.reversed()));

        expectOk(staff.delete(RANGES + "/" + id + "?version=" + range(200000).get("version").asLong()));
        expect("PRICE_RANGE_DELETED", id, "200,000원 이상", "하한: 200,000원 → -", "상한: 없음 → -");
        assertThat(logs.actionsOf(staff.id())).hasSize(4);
    }

    @Test
    void 약관의_처리는_본문_전체를_남긴다() throws Exception {
        JsonNode created = expectCreated(staff.post(TERMS, body(Map.of("type", "PRIVACY_POLICY", "body", "처음 본문",
                "effectiveDate", "2027-02-01"))));
        String path = TERMS + "/" + created.get("id").asLong();
        String name = "개인정보처리방침 v2";
        expect("TERMS_CREATED", created.get("id").asLong(), name, "시행일: - → 2027-02-01", "본문: - → 처음 본문");

        JsonNode updated = expectOk(staff.put(path, body(Map.of("body", "고친 본문\n둘째 줄", "effectiveDate", "2027-02-01",
                "version", created.get("version").asLong()))));
        expect("TERMS_UPDATED", created.get("id").asLong(), name, "본문: 처음 본문 → 고친 본문\n둘째 줄");

        expectOk(staff.delete(path + "?version=" + updated.get("version").asLong()));
        expect("TERMS_DELETED", created.get("id").asLong(), name, "시행일: 2027-02-01 → -",
                "본문: 고친 본문\n둘째 줄 → -");
        assertThat(logs.actionsOf(staff.id())).hasSize(3);
    }

    @Test
    void 거절된_변경은_남기지_않는다() throws Exception {
        long id = jdbc.sql("""
                insert into category (name, icon, display_order, hidden, version, created_at, updated_at)
                values ('기록-하나', 'AMPHORA', 100, false, 3, now(), now()),
                       ('기록-둘', 'AMPHORA', 101, false, 0, now(), now()) returning id""").query(Long.class).list()
                .getFirst();
        // CSRF 쿠키를 먼저 받아 둠
        expectOk(staff.get(CATEGORIES));
        String old = "{\"name\":\"기록-셋\",\"icon\":\"MUSIC\",\"hidden\":false,\"version\":2}";
        expectError(staff.put(CATEGORIES + "/" + id, old), 409, "CONFLICT_MODIFIED");
        expectError(staff.put(CATEGORIES + "/" + id, old.replace("셋", "둘").replace(":2}", ":3}")), 422,
                "CATEGORY_NAME_DUPLICATED");
        expectError(staff.delete(CATEGORIES + "/" + id + "?version=2"), 409, "CONFLICT_MODIFIED");
        expectError(staff.post(CATEGORIES, "{\"name\":\"\",\"icon\":\"MUSIC\"}"), 400, "VALIDATION_FAILED");
        expectError(staff.post(RANGES, "{\"lowerBound\":10,\"upperBound\":20}"), 422, "PRICE_RANGE_OVERLAPPED");
        JsonNode first = range(0);
        expectError(staff.delete(RANGES + "/" + first.get("id").asLong() + "?version=9"), 409, "CONFLICT_MODIFIED");
        long current = currentTerms("PRIVACY_POLICY");
        expectError(staff.delete(TERMS + "/" + current + "?version=0"), 422, "TERMS_ALREADY_EFFECTIVE");
        expectError(staff.post(TERMS, body(Map.of("type", "PRIVACY_POLICY", "body", "본문", "effectiveDate",
                "2027-01-06"))), 400, "VALIDATION_FAILED");

        assertThat(logs.actionsOf(staff.id())).isEmpty();
    }

    private void expect(String action, Long targetId, String targetName, String... changes) {
        ActionLog log = logs.lastActionOf(staff.id());
        assertThat(log.action()).isEqualTo(action);
        assertThat(log.targetType()).isEqualTo(AuditAction.valueOf(action).targetType().name());
        assertThat(log.targetId()).isEqualTo(targetId);
        assertThat(log.targetName()).isEqualTo(targetName);
        assertThat(log.memberId()).isNull();
        assertThat(log.reason()).isNull();
        assertThat(log.changes()).containsExactly(changes);
    }

    private void expectOnly(String action, Long targetId, String targetName, String... changes) {
        assertThat(logs.actionsOf(staff.id())).hasSize(1);
        expect(action, targetId, targetName, changes);
    }

    private java.net.http.HttpResponse<String> updateCategory(long id, String name, String icon, boolean hidden,
            JsonNode seen) throws Exception {
        return staff.put(CATEGORIES + "/" + id, body(Map.of("name", name, "icon", icon, "hidden", hidden,
                "version", seen.get("version").asLong())));
    }

    private JsonNode range(int lower) throws Exception {
        return expectOk(staff.get(RANGES)).get("items").valueStream()
                .filter(item -> item.get("lowerBound").asInt() == lower).findFirst().orElseThrow();
    }

    private static String range(int lower, int upper, JsonNode seen) {
        return "{\"lowerBound\":%d,\"upperBound\":%d,\"version\":%d}".formatted(lower, upper,
                seen.get("version").asLong());
    }

    private JsonNode find(String path, long id) {
        try {
            return expectOk(staff.get(path)).get("items").valueStream()
                    .filter(item -> item.get("id").asLong() == id).findFirst().orElseThrow();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private String order(List<JsonNode> items) {
        return body(Map.of("items", items.stream().map(item -> Map.of("id", item.get("id").asLong(), "version",
                item.get("version").asLong())).toList()));
    }
}
