package com.gachibook.audit;

import static java.util.Map.entry;
import static org.assertj.core.api.Assertions.assertThat;

import com.eatthepath.otp.TimeBasedOneTimePasswordGenerator;
import com.gachibook.common.security.Role;
import com.gachibook.home.HomeTestBase;
import com.gachibook.operator.account.OperatorAccount;
import com.gachibook.program.ConfirmMode;
import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.support.CookieBrowser;
import java.net.URLEncoder;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import javax.crypto.spec.SecretKeySpec;
import org.apache.commons.codec.binary.Base32;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import tools.jackson.databind.JsonNode;

/**
 * 관리 기능에 운영 기록이 빠지지 않았는지 (012 SC-001, research R14)
 *
 * <p>관리자 API나 호스트의 예약 API를 더하면 이 표에 없어 실패한다. 무엇을 남길지 정해 기록을 붙이고 표에 적는다.
 * 남기지 않으면 이유를 적는다. 이유의 원천은 integration 1장과 2장이다.
 */
class AuditCoverageTest extends HomeTestBase {

    private static final String ADMIN = "/api/admin";
    private static final String NO_PERSONAL_DATA = "회원의 개인정보가 없는 조회";
    private static final String NO_ORIGINAL = "원본 개인정보가 없는 조회";
    private static final String EMPLOYEE = "직원 정보";
    private static final String LOGIN_STEP = "로그인의 성공과 실패가 아닌 단계";
    private static final String COUNT_ONLY = "건수만 돌려줌";

    /** 작업 기록을 남기는 API */
    private static final Set<String> ACTIONS = Set.of(
            "POST /api/admin/audit-checks",
            "POST /api/admin/banners", "PUT /api/admin/banners/{id}", "DELETE /api/admin/banners/{id}",
            "POST /api/admin/categories", "PUT /api/admin/categories/{id}", "PUT /api/admin/categories/order",
            "DELETE /api/admin/categories/{id}",
            "POST /api/admin/host-reviews/{id}/approval", "POST /api/admin/host-reviews/{id}/rejection",
            "POST /api/admin/hosts/{memberId}/suspension", "POST /api/admin/hosts/{memberId}/suspension-release",
            "POST /api/admin/notices", "PUT /api/admin/notices/{id}", "DELETE /api/admin/notices/{id}",
            "POST /api/admin/notices/{id}/hide", "POST /api/admin/notices/{id}/show",
            "POST /api/admin/operators", "PUT /api/admin/operators/{id}", "POST /api/admin/operators/{id}/activate",
            "POST /api/admin/operators/{id}/deactivate", "POST /api/admin/operators/{id}/otp-reset",
            "POST /api/admin/operators/{id}/password-reset",
            "POST /api/admin/price-ranges", "PUT /api/admin/price-ranges/{id}", "PUT /api/admin/price-ranges/order",
            "DELETE /api/admin/price-ranges/{id}",
            "POST /api/admin/programs/{id}/hiding", "POST /api/admin/programs/{id}/hiding-release",
            "POST /api/admin/recommended-programs", "PUT /api/admin/recommended-programs/{id}",
            "PUT /api/admin/recommended-programs/order", "DELETE /api/admin/recommended-programs/{id}",
            "POST /api/admin/terms", "PUT /api/admin/terms/{id}", "DELETE /api/admin/terms/{id}");

    /** 접근 기록을 남기는 API. 목록은 개인정보로 찾았을 때 남는다 */
    private static final Set<String> ACCESSES = Set.of(
            "GET /api/admin/access-logs", "GET /api/admin/audit-logs",
            "POST /api/admin/auth/login", "POST /api/admin/auth/otp", "POST /api/admin/auth/otp-enrollment/confirm",
            "GET /api/admin/bookings", "GET /api/admin/bookings/{id}", "POST /api/admin/bookings/exports",
            "POST /api/admin/bookings/original-exports",
            "GET /api/admin/host-reviews/{id}", "GET /api/admin/hosts", "GET /api/admin/hosts/{memberId}",
            "GET /api/admin/members", "GET /api/admin/members/{memberId}", "POST /api/admin/members/exports",
            "POST /api/admin/members/original-exports",
            "GET /api/host/bookings", "GET /api/host/bookings/{id}", "POST /api/host/bookings/{id}/confirmation",
            "POST /api/host/bookings/{id}/rejection", "POST /api/host/bookings/{id}/cancellation",
            "POST /api/host/bookings/{id}/no-show", "POST /api/host/bookings/{id}/no-show-withdrawal");

    /** 남기지 않는 API와 이유 */
    private static final Map<String, String> UNRECORDED = Map.ofEntries(
            entry("GET /api/admin/audit-checks", "이름으로 찾지 않는 운영 기록의 조회"),
            entry("GET /api/admin/purge-logs", "이름으로 찾지 않는 운영 기록의 조회"),
            entry("GET /api/admin/audit-logs/filter-options", "이름으로 찾지 않는 운영 기록의 조회"),
            entry("GET /api/admin/audit-logs/{id}/changes", "이름으로 찾지 않는 운영 기록의 조회"),
            entry("GET /api/admin/auth/session", LOGIN_STEP),
            entry("POST /api/admin/auth/logout", LOGIN_STEP),
            entry("POST /api/admin/auth/refresh", LOGIN_STEP),
            entry("POST /api/admin/auth/password", LOGIN_STEP),
            entry("POST /api/admin/auth/otp-enrollment", LOGIN_STEP),
            entry("GET /api/admin/me", EMPLOYEE),
            entry("PUT /api/admin/me/password", "FR-001의 작업이 아닌 내 계정 처리"),
            entry("GET /api/admin/operators", EMPLOYEE),
            entry("GET /api/admin/operators/{id}", EMPLOYEE),
            entry("POST /api/admin/images", "붙이는 처리가 기록됨"),
            entry("GET /api/admin/banners", NO_PERSONAL_DATA),
            entry("GET /api/admin/banners/{id}", NO_PERSONAL_DATA),
            entry("GET /api/admin/banners/next-order", NO_PERSONAL_DATA),
            entry("GET /api/admin/categories", NO_PERSONAL_DATA),
            entry("GET /api/admin/price-ranges", NO_PERSONAL_DATA),
            entry("GET /api/admin/terms", NO_PERSONAL_DATA),
            entry("GET /api/admin/terms/{id}", NO_PERSONAL_DATA),
            entry("GET /api/admin/notices", NO_PERSONAL_DATA),
            entry("GET /api/admin/notices/{id}", NO_PERSONAL_DATA),
            entry("GET /api/admin/notices/recipient-count", COUNT_ONLY),
            entry("GET /api/admin/recommended-programs", NO_PERSONAL_DATA),
            entry("GET /api/admin/program-options", NO_PERSONAL_DATA),
            entry("GET /api/admin/host-reviews", "이름, 이메일, 연락처로 찾지 않는 목록"),
            entry("GET /api/admin/host-reviews/pending-count", COUNT_ONLY),
            entry("GET /api/admin/hosts/{memberId}/programs", NO_ORIGINAL),
            entry("GET /api/admin/members/{memberId}/bookings", NO_ORIGINAL),
            entry("GET /api/admin/programs", NO_ORIGINAL),
            entry("GET /api/admin/programs/filter-options", NO_ORIGINAL),
            entry("GET /api/admin/programs/{id}", NO_ORIGINAL),
            entry("GET /api/admin/programs/{id}/schedules", NO_ORIGINAL),
            entry("GET /api/host/bookings/filter-options", NO_ORIGINAL),
            entry("GET /api/host/bookings/pending-count", COUNT_ONLY),
            entry("POST /api/host/bookings/confirmations", COUNT_ONLY));

    @Autowired
    RequestMappingHandlerMapping requestMappingHandlerMapping;

    private final Set<String> called = new TreeSet<>();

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
    void 모든_API에_남길_기록이나_남기지_않는_이유가_있다() {
        List<String> served = requestMappingHandlerMapping.getHandlerMethods().keySet().stream()
                .flatMap(api -> api.getPatternValues().stream()
                        .filter(path -> path.startsWith("/api/admin/") || path.startsWith("/api/host/bookings"))
                        // 역할을 확인하는 시험용 API
                        .filter(path -> !path.contains("probe"))
                        .flatMap(path -> api.getMethodsCondition().getMethods().stream()
                                .map(method -> method + " " + path))).toList();

        List<String> written = Stream.of(ACTIONS, ACCESSES, UNRECORDED.keySet()).flatMap(Collection::stream).toList();

        assertThat(written).doesNotHaveDuplicates();
        assertThat(served).containsExactlyInAnyOrderElementsOf(written);
    }

    @Test
    void 기록한다고_적은_API는_부를_때마다_정확히_하나를_남긴다() throws Exception {
        Staff operations = staff(Role.OPERATIONS);
        Staff root = staff(Role.SUPER_ADMIN);
        // PUT과 DELETE가 쓸 CSRF 쿠키를 먼저 받아 둠
        for (Staff one : List.of(staff, operations, root)) {
            expectOk(one.get("/api/categories"));
        }
        catalog();
        contents();
        hosts(operations);
        bookings(operations, root);
        operators();
        audits();
        logins();

        assertThat(called).containsExactlyInAnyOrderElementsOf(
                Stream.of(ACTIONS, ACCESSES).flatMap(Collection::stream).toList());
    }

    private void catalog() throws Exception {
        String categories = ADMIN + "/categories";
        JsonNode category = call(staff, "POST", categories, "", Map.of("name", "기록-도예", "icon", "AMPHORA"));
        call(staff, "PUT", categories, "/order", order(categories));
        category = call(staff, "PUT", categories + "/{id}", id(category), Map.of("name", "기록-도자기", "icon", "AMPHORA",
                "hidden", true, "version", current(categories, category)));
        call(staff, "DELETE", categories + "/{id}", id(category) + "?version=" + version(category), null);

        String ranges = ADMIN + "/price-ranges";
        JsonNode last = expectOk(staff.get(ranges)).get("items").valueStream()
                .filter(item -> item.get("lowerBound").asInt() == 100000).findFirst().orElseThrow();
        call(staff, "PUT", ranges + "/{id}", id(last),
                Map.of("lowerBound", 100000, "upperBound", 200000, "version", version(last)));
        call(staff, "POST", ranges, "", Map.of("lowerBound", 200000));
        call(staff, "PUT", ranges, "/order", order(ranges));
        JsonNode added = expectOk(staff.get(ranges)).get("items").valueStream()
                .filter(item -> item.get("lowerBound").asInt() == 200000).findFirst().orElseThrow();
        call(staff, "DELETE", ranges + "/{id}", id(added) + "?version=" + version(added), null);

        String terms = ADMIN + "/terms";
        JsonNode version = call(staff, "POST", terms, "", Map.of("type", "PRIVACY_POLICY", "body", "본문",
                "effectiveDate", "2027-02-01"));
        version = call(staff, "PUT", terms + "/{id}", id(version), Map.of("body", "고친 본문", "effectiveDate",
                "2027-02-01", "version", version(version)));
        call(staff, "DELETE", terms + "/{id}", id(version) + "?version=" + version(version), null);
    }

    private void contents() throws Exception {
        Map<String, Object> form = bannerForm("NONE", null);
        JsonNode banner = call(staff, "POST", BANNERS, "", form);
        banner = call(staff, "PUT", BANNERS + "/{id}", id(banner), with(form, "version", version(banner)));
        call(staff, "DELETE", BANNERS + "/{id}", id(banner) + "?version=" + version(banner), null);

        String notices = ADMIN + "/notices";
        Map<String, Object> draft = Map.of("title", "제목", "body", "본문", "audience", "ALL", "pinned", false,
                "operational", false, "publish", Map.of("mode", "DRAFT"));
        JsonNode deleted = call(staff, "POST", notices, "", draft);
        call(staff, "DELETE", notices + "/{id}", id(deleted) + "?version=" + version(deleted), null);
        JsonNode notice = expectCreated(staff.post(notices, body(draft)));
        notice = call(staff, "PUT", notices + "/{id}", id(notice),
                with(with(new java.util.LinkedHashMap<>(draft), "publish", Map.of("mode", "NOW")), "version",
                        version(notice)));
        notice = call(staff, "POST", notices + "/{id}/hide", id(notice), Map.of("version", version(notice)));
        call(staff, "POST", notices + "/{id}/show", id(notice), Map.of("version", version(notice)));
    }

    private void hosts(Staff operations) throws Exception {
        App host = loggedIn(EMAIL);
        long rejected = applied(host, "흙과손");
        call(operations, "POST", REVIEWS + "/{id}/rejection", String.valueOf(rejected),
                Map.of("version", version(rejected), "reason", "사유"));
        long review = applied(host, "흙과손");
        call(operations, "GET", REVIEWS + "/{id}", String.valueOf(review), null);
        call(operations, "POST", REVIEWS + "/{id}/approval", String.valueOf(review),
                Map.of("version", version(review)));
        String hostId = String.valueOf(memberId(EMAIL));
        call(operations, "GET", HOSTS, "?memberName=" + encoded("김가치"), null);
        call(operations, "GET", HOSTS + "/{memberId}", hostId, null);
        call(operations, "POST", HOSTS + "/{memberId}/suspension", hostId, Map.of("reason", "사유"));
        call(operations, "POST", HOSTS + "/{memberId}/suspension-release", hostId, Map.of());

        String program = String.valueOf(shown(again(EMAIL), "물레 체험"));
        call(staff, "POST", RECOMMENDATIONS, "", recommendationForm(Long.parseLong(program)));
        JsonNode recommended = recommendations().getFirst();
        call(staff, "PUT", RECOMMENDATIONS, "/order", order(RECOMMENDATIONS));
        call(staff, "PUT", RECOMMENDATIONS + "/{id}", id(recommended), Map.of("startsAt", "2027-01-04T03:00:00Z",
                "endsAt", "2027-01-31T15:00:00Z", "version", version(recommendations().getFirst())));
        call(staff, "DELETE", RECOMMENDATIONS + "/{id}", id(recommended) + "?version="
                + version(recommendations().getFirst()), null);
        call(operations, "POST", ADMIN_PROGRAMS + "/{id}/hiding", program, Map.of("reason", "사유"));
        call(operations, "POST", ADMIN_PROGRAMS + "/{id}/hiding-release", program, Map.of());
    }

    private void bookings(Staff operations, Staff root) throws Exception {
        App host = again(EMAIL);
        long program = published(host, singleForm(ConfirmMode.APPROVAL));
        ProgramSchedule schedule = newSchedule(program, DAY.multipliedBy(3));
        newMember(GUEST);
        long rejected = requestedBooking(GUEST, schedule, 1);
        String members = ADMIN + "/members";
        call(operations, "GET", members, "?email=guest", null);
        call(operations, "GET", members + "/{memberId}", String.valueOf(memberId(GUEST)), null);
        String bookings = ADMIN + "/bookings";
        call(operations, "GET", bookings, "?guestPhone=5678", null);
        call(operations, "GET", bookings + "/{id}", String.valueOf(rejected), null);
        for (String list : List.of(members, bookings)) {
            call(operations, "POST", list, "/exports", Map.of());
            call(root, "POST", list, "/original-exports", Map.of("reason", "사유"));
        }

        call(host, "GET", HOST_BOOKINGS, "", null);
        call(host, "GET", HOST_BOOKINGS + "/{id}", String.valueOf(rejected), null);
        call(host, "POST", HOST_BOOKINGS + "/{id}/rejection", String.valueOf(rejected), Map.of("reason", "사유"));
        String booking = String.valueOf(requestedBooking(GUEST, schedule, 1));
        call(host, "POST", HOST_BOOKINGS + "/{id}/confirmation", booking, Map.of());
        call(host, "POST", HOST_BOOKINGS + "/{id}/cancellation", booking, Map.of("reason", "사유"));
        long finished = confirmedBooking(GUEST, schedule, 1);
        time.advance(DAY.multipliedBy(3).plus(Duration.ofHours(3)));
        setBookingStatus(finished, "COMPLETED");
        host = again(EMAIL);
        call(host, "POST", HOST_BOOKINGS + "/{id}/no-show", String.valueOf(finished), Map.of());
        call(host, "POST", HOST_BOOKINGS + "/{id}/no-show-withdrawal", String.valueOf(finished), Map.of());
    }

    // 시계를 돌렸으므로 새로 로그인한 운영자를 씀
    private void operators() throws Exception {
        Staff root = staff(Role.SUPER_ADMIN);
        expectOk(root.get("/api/categories"));
        String operators = ADMIN + "/operators";
        call(root, "POST", operators, "", Map.of("name", "이담당", "email", "new@gachibook.example", "roles",
                List.of("CONTENT")));
        // OTP를 등록한 운영자
        String id = String.valueOf(staff(Role.CONTENT).id());
        long version = this.operators.findById(Long.valueOf(id)).orElseThrow().getVersion();
        call(root, "PUT", operators + "/{id}", id, Map.of("name", "박담당", "roles", List.of("CONTENT"), "version",
                version));
        for (String action : List.of("otp-reset", "password-reset", "deactivate", "activate")) {
            call(root, "POST", operators + "/{id}/" + action, id, Map.of());
        }
    }

    private void audits() throws Exception {
        Staff root = staff(Role.SUPER_ADMIN);
        call(root, "GET", ADMIN + "/audit-logs", "?target=" + encoded("김가치"), null);
        call(root, "GET", ADMIN + "/access-logs", "?target=" + encoded("김가치"), null);
        // 점검할 수 있는 지난달의 기록
        jdbc.sql("""
                insert into purge_log (member_id, items, reason, processed_by, created_at)
                values (1, '["이름"]', '회원 탈퇴', '시스템', '2026-12-10T00:00:00Z')""").update();
        call(root, "POST", ADMIN + "/audit-checks", "", Map.of("month", "2026-12"));
    }

    private void logins() throws Exception {
        String auth = ADMIN + "/auth";
        String email = "login@gachibook.example";
        operators.save(new OperatorAccount("김운영", email, Set.of(Role.CONTENT), passwords.encode("Temp-pass-123"),
                time.instant().plus(DAY)));
        CookieBrowser browser = new CookieBrowser(this);
        call(browser, "POST", auth, "/login", Map.of("email", email, "password", "Wrong-pass-1"));
        expectOk(browser.post(auth + "/login", body(Map.of("email", email, "password", "Temp-pass-123"))));
        expectOk(browser.post(auth + "/password",
                body(Map.of("currentPassword", "Temp-pass-123", "newPassword", "New-pass-456"))));
        String key = expectOk(browser.post(auth + "/otp-enrollment", "")).get("manualKey").asString();
        call(browser, "POST", auth, "/otp-enrollment/confirm", Map.of("code", code(key)));
        time.advance(Duration.ofSeconds(30));
        expectOk(browser.post(auth + "/login", body(Map.of("email", email, "password", "New-pass-456"))));
        call(browser, "POST", auth, "/otp", Map.of("code", code(key)));
    }

    private String code(String otpKey) throws Exception {
        return new TimeBasedOneTimePasswordGenerator().generateOneTimePasswordString(
                new SecretKeySpec(new Base32().decode(otpKey), "HmacSHA1"), time.instant(), Locale.ROOT);
    }

    /**
     * API를 한 번 부르고 기록이 정해진 테이블에만 하나 늘었는지 확인
     *
     * @param path 주소의 모양. {@code {id}}가 있으면 값으로 바꾼다
     * @param value {@code {id}}에 넣을 값과 그 뒤의 조건. 자리가 없으면 주소 뒤에 붙인다
     */
    private JsonNode call(CookieBrowser actor, String method, String path, String value, Map<String, ?> form)
            throws Exception {
        return call(method, path, value, url -> switch (method) {
            case "GET" -> actor.get(url);
            case "DELETE" -> actor.delete(url);
            case "PUT" -> actor.put(url, body(form));
            default -> actor.post(url, body(form));
        });
    }

    private JsonNode call(App actor, String method, String path, String value, Map<String, ?> form)
            throws Exception {
        return call(method, path, value,
                url -> method.equals("GET") ? actor.get(url) : actor.post(url, body(form)));
    }

    private interface Request {

        HttpResponse<String> send(String url) throws Exception;
    }

    private JsonNode call(String method, String path, String value, Request request) throws Exception {
        boolean placed = path.contains("{");
        String url = placed ? path.replaceFirst("\\{\\w+}", value) : path + value;
        String api = method + " " + (placed ? path : url.replaceFirst("\\?.*", ""));
        int actions = count("audit_log");
        int accesses = count("access_log");

        HttpResponse<String> response = request.send(url);

        // 로그인은 틀린 비밀번호로 불러도 기록이 남음
        assertThat(response.statusCode()).as(api + " " + response.body())
                .isIn(api.endsWith("/auth/login") ? Set.of(422) : Set.of(200, 201));
        assertThat(count("audit_log") - actions).as("작업 기록: " + api).isEqualTo(ACTIONS.contains(api) ? 1 : 0);
        assertThat(count("access_log") - accesses).as("접근 기록: " + api).isEqualTo(ACCESSES.contains(api) ? 1 : 0);
        called.add(api);
        return api.contains("exports") ? null : mapper.readTree(response.body()).get("data");
    }

    private Map<String, Object> order(String path) throws Exception {
        return Map.of("items", expectOk(staff.get(path)).get("items").valueStream()
                .map(item -> Map.of("id", item.get("id").asLong(), "version", version(item))).toList());
    }

    private long current(String path, JsonNode seen) throws Exception {
        return expectOk(staff.get(path)).get("items").valueStream()
                .filter(item -> item.get("id").asLong() == seen.get("id").asLong())
                .map(AuditCoverageTest::version).toList().getFirst();
    }

    private static String id(JsonNode node) {
        return node.get("id").asString();
    }

    private static long version(JsonNode node) {
        return node.get("version").asLong();
    }

    private static String encoded(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
