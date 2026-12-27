package com.gachibook.audit.access;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.program.ConfirmMode;
import com.gachibook.support.AuditLogs;
import com.gachibook.support.BookingApiTestBase;
import java.net.URLEncoder;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.Test;

/** 접근 기록을 남기지 못하면 개인정보를 주지 않는지 (012 FR-006). 로그인은 {@link LoginLogTest}가 본다 */
class AccessLogFailureTest extends BookingApiTestBase {

    @Test
    void 기록하지_못하면_개인정보도_파일도_나가지_않는다() throws Exception {
        App host = host();
        long review = nameRequested(host, "물레방");
        newMember(GUEST);
        jdbc.sql("update member set name = '남궁지움', phone = '01098765432' where email in (?, ?)").param(EMAIL)
                .param(GUEST).update();
        long booking = requestedBooking(GUEST, newSchedule(published(host, singleForm(ConfirmMode.APPROVAL)), DAY), 1);
        Staff staff = staff(Role.OPERATIONS);
        Staff root = staff(Role.SUPER_ADMIN);
        String name = URLEncoder.encode("남궁", StandardCharsets.UTF_8);
        // CSRF 쿠키를 먼저 받아 둠
        expectOk(staff.get(HOSTS));
        expectOk(root.get(HOSTS));
        Map<String, Callable<HttpResponse<String>>> requests = new LinkedHashMap<>();
        requests.put("A-05", () -> staff.get(REVIEWS + "/" + review));
        requests.put("A-06", () -> staff.get(HOSTS + "?memberName=" + name));
        requests.put("A-07", () -> staff.get(HOSTS + "/" + memberId(EMAIL)));
        requests.put("A-08", () -> staff.get("/api/admin/members?name=" + name));
        requests.put("A-08 파일", () -> staff.post("/api/admin/members/exports", "{}"));
        requests.put("A-08 원본", () -> root.post("/api/admin/members/original-exports", "{\"reason\":\"사유\"}"));
        requests.put("A-09", () -> staff.get("/api/admin/members/" + memberId(GUEST)));
        requests.put("A-12", () -> staff.get("/api/admin/bookings?guestPhone=5432"));
        requests.put("A-12 파일", () -> staff.post("/api/admin/bookings/exports", "{}"));
        requests.put("A-12 원본", () -> root.post("/api/admin/bookings/original-exports", "{\"reason\":\"사유\"}"));
        requests.put("A-13", () -> staff.get("/api/admin/bookings/" + booking));
        requests.put("A-26 작업 기록", () -> root.get("/api/admin/audit-logs?target=" + name));
        requests.put("A-26 접근 기록", () -> root.get("/api/admin/access-logs?target=" + name));
        requests.put("H-07", () -> host.get(HOST_BOOKINGS));
        requests.put("H-08", () -> host.get(HOST_BOOKINGS + "/" + booking));
        requests.put("H-08 처리", () -> process(host, booking, "confirmation"));

        new AuditLogs(jdbc).whileFailing("access_log", () -> {
            for (var request : requests.entrySet()) {
                HttpResponse<String> response = request.getValue().call();
                assertThat(response.statusCode()).as(request.getKey() + " " + response.body()).isEqualTo(500);
                expectError(response, 500, "TEMPORARY_ERROR");
                assertThat(response.body()).as(request.getKey()).doesNotContain("남궁지움", "01098765432", EMAIL, GUEST);
                assertThat(response.headers().firstValue("Content-Disposition")).isEmpty();
                assertThat(response.headers().firstValue("X-File-Password")).isEmpty();
            }
        });

        // 처리는 이미 끝났고, 다시 열면 바뀐 상태가 보임 (research R9)
        assertThat(hostBooking(host, booking).get("status").asString()).isEqualTo("CONFIRMED");
    }
}
