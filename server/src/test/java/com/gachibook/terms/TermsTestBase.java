package com.gachibook.terms;

import static com.gachibook.common.security.PrincipalType.OPERATOR;

import com.gachibook.common.security.Role;
import com.gachibook.support.ApiTestBase;
import com.gachibook.support.OperatorRows;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 약관 테스트의 기반. 세 종류의 v1만 시행 중이고 오늘은 2027-03-10이다 */
abstract class TermsTestBase extends ApiTestBase {

    static final String ADMIN = "/api/admin/terms";
    static final String SERVICE = "TERMS_OF_SERVICE";
    static final String CONSENT = "PRIVACY_CONSENT";
    static final String POLICY = "PRIVACY_POLICY";
    static final long CONTENT = 1;
    static final long OPERATIONS = 2;
    static final long SUPER_ADMIN = 3;
    static final LocalDate TODAY = LocalDate.of(2027, 3, 10);

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    DataSource dataSource;

    @Autowired
    JsonMapper mapper;

    long serviceV1;
    long consentV1;
    long policyV1;

    @BeforeEach
    void data() {
        operators.put(CONTENT, Role.CONTENT);
        operators.put(OPERATIONS, Role.OPERATIONS);
        operators.put(SUPER_ADMIN, Role.SUPER_ADMIN);
        OperatorRows.create(jdbc, CONTENT, OPERATIONS, SUPER_ADMIN);
        clock.setTo(TODAY.atTime(12, 0));
        jdbc.execute("truncate terms_consent, terms_version restart identity");
        serviceV1 = insert(SERVICE, 1, LocalDate.of(2026, 12, 24));
        consentV1 = insert(CONSENT, 1, LocalDate.of(2026, 12, 24));
        policyV1 = insert(POLICY, 1, LocalDate.of(2026, 12, 24));
    }

    /** 시행일 7일 전에 게시한 버전 넣기 */
    long insert(String type, int versionNo, LocalDate effectiveDate) {
        return jdbc.queryForObject(insertSql(type, versionNo, effectiveDate) + " returning id", Long.class);
    }

    static String insertSql(String type, int versionNo, LocalDate effectiveDate) {
        return """
                insert into terms_version (type, version_no, body, effective_date, version, created_at, updated_at)
                values ('%s', %d, '%s v%d', '%s', 0, '%s 00:00+09', now())"""
                .formatted(type, versionNo, type, versionNo, effectiveDate, effectiveDate.minusDays(7));
    }

    HttpResponse<String> create(String type, String body, LocalDate effectiveDate) throws Exception {
        return sendJson("POST", ADMIN, bearer(OPERATOR, CONTENT), mapper.writeValueAsString(
                Map.of("type", type, "body", body, "effectiveDate", effectiveDate.toString())));
    }

    HttpResponse<String> update(long id, String body, LocalDate effectiveDate, long version) throws Exception {
        return sendJson("PUT", ADMIN + "/" + id, bearer(OPERATOR, CONTENT), mapper.writeValueAsString(
                Map.of("body", body, "effectiveDate", effectiveDate.toString(), "version", version)));
    }

    HttpResponse<String> delete(long id, long version) throws Exception {
        return send("DELETE", ADMIN + "/" + id + "?version=" + version, bearer(OPERATOR, CONTENT));
    }

    JsonNode detail(long id) throws Exception {
        return expectOk(get(ADMIN + "/" + id, bearer(OPERATOR, CONTENT)));
    }

    /** 관리 목록을 "버전 상태"로 */
    List<String> statuses(String type) throws Exception {
        return expectOk(get(ADMIN + "?type=" + type, bearer(OPERATOR, CONTENT))).get("items").valueStream()
                .map(item -> item.get("versionNo").asInt() + " " + item.get("status").asString()).toList();
    }

    int count(String type) {
        return jdbc.queryForObject("select count(*) from terms_version where type = ?", Integer.class, type);
    }
}
