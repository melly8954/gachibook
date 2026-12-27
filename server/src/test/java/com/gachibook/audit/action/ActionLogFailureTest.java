package com.gachibook.audit.action;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.home.HomeTestBase;
import com.gachibook.support.AuditLogs;
import java.net.http.HttpResponse;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.Test;

/** 작업 기록을 남기지 못하면 처리하지 않는지 (012 FR-006) */
class ActionLogFailureTest extends HomeTestBase {

    /** 되돌아갔는지 볼 테이블 */
    private static final List<String> TABLES = List.of("host", "host_review", "host_suspension", "program",
            "notification", "category", "price_range", "terms_version", "banner", "recommended_program", "notice",
            "operator_account");

    @Test
    void 기록을_남기지_못하면_변경도_되돌아간다() throws Exception {
        App host = host();
        long hostId = memberId(EMAIL);
        long program = shown(host, "물레 체험");
        long review = applied(loggedIn("b@example.com"), "새공방");
        Staff operations = staff(Role.OPERATIONS);
        Staff root = staff(Role.SUPER_ADMIN);
        Map<String, Object> banner = bannerForm("NONE", null);
        Map<String, Callable<HttpResponse<String>>> requests = new LinkedHashMap<>();
        requests.put("입점 승인", () -> approve(operations, review, version(review)));
        requests.put("활동 정지", () -> suspend(operations, hostId, "사유"));
        requests.put("프로그램 비공개", () -> hide(operations, program, "사유"));
        requests.put("카테고리", () -> staff.post("/api/admin/categories", "{\"name\":\"실패\",\"icon\":\"MUSIC\"}"));
        requests.put("가격 구간", () -> staff.put("/api/admin/price-ranges/order", priceOrder()));
        requests.put("약관", () -> staff.post("/api/admin/terms",
                "{\"type\":\"PRIVACY_POLICY\",\"body\":\"본문\",\"effectiveDate\":\"2027-02-01\"}"));
        requests.put("배너", () -> staff.post(BANNERS, body(banner)));
        requests.put("추천", () -> recommend(program));
        requests.put("공지", () -> staff.post("/api/admin/notices", """
                {"title":"제목","body":"본문","audience":"ALL","pinned":false,"operational":false,
                 "publish":{"mode":"NOW"}}"""));
        requests.put("운영자 계정", () -> root.post("/api/admin/operators",
                "{\"name\":\"이름\",\"email\":\"fail@gachibook.example\",\"roles\":[\"CONTENT\"]}"));
        List<String> before = state();

        new AuditLogs(jdbc).whileFailing("audit_log", () -> {
            for (var request : requests.entrySet()) {
                HttpResponse<String> response = request.getValue().call();
                assertThat(response.statusCode()).as(request.getKey() + " " + response.body()).isEqualTo(500);
                expectError(response, 500, "TEMPORARY_ERROR");
            }
        });

        assertThat(state()).isEqualTo(before);
        // 처리 자체는 되는 요청이었음
        expectNull(suspend(operations, hostId, "사유"));
    }

    private String priceOrder() throws Exception {
        return body(Map.of("items", expectOk(staff.get("/api/admin/price-ranges")).get("items").valueStream()
                .map(item -> Map.of("id", item.get("id").asLong(), "version", item.get("version").asLong())).toList()
                .reversed()));
    }

    private List<String> state() {
        return TABLES.stream().map(table -> table + jdbc.sql(
                "select coalesce(string_agg(t::text, ';' order by t::text), '') from " + table + " t")
                .query(String.class).single()).toList();
    }
}
