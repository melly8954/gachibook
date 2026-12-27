package com.gachibook.notice;

import static com.gachibook.common.security.PrincipalType.OPERATOR;
import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.support.ApiTestBase;
import com.gachibook.support.FakeAccountStatusReader.HostStatus;
import com.gachibook.support.OperatorRows;
import com.gachibook.support.TestImages;
import java.net.http.HttpResponse;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 공지 테스트의 기반. 공지가 하나도 없고 지금은 {@link #NOW}다 */
abstract class NoticeTestBase extends ApiTestBase {

    static final String ADMIN = "/api/admin/notices";
    static final String GUEST = "/api/notices";
    static final String HOST = "/api/host/notices";
    static final long CONTENT = 1;
    static final long OPERATIONS = 2;
    static final long SUPER_ADMIN = 3;
    static final long MEMBER_ID = 4;
    static final long HOST_ID = 5;
    static final Instant NOW = Instant.parse("2027-03-10T03:00:00Z");

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    DataSource dataSource;

    @Autowired
    JsonMapper mapper;

    @BeforeEach
    void data() {
        operators.put(CONTENT, Role.CONTENT);
        operators.put(OPERATIONS, Role.OPERATIONS);
        operators.put(SUPER_ADMIN, Role.SUPER_ADMIN);
        OperatorRows.create(jdbc, CONTENT, OPERATIONS, SUPER_ADMIN);
        members.putMember(MEMBER_ID, HostStatus.NONE);
        members.putMember(HOST_ID, HostStatus.ACTIVE);
        clock.setTo(NOW);
        clearNotices();
    }

    // 다른 테스트가 사진을 지울 수 있게 남기지 않음
    @AfterEach
    void clearNotices() {
        jdbc.execute("truncate notice, notice_image, banner restart identity");
    }

    /** 게시 중인 전체 공지 */
    long published(String title) {
        return insert(title, "ALL", "PUBLISHED", NOW.minusSeconds(60), false);
    }

    /** 그 상태의 공지. 상태는 화면에 보이는 네 가지다 */
    long inStatus(NoticeDisplayStatus status) {
        return switch (status) {
            case DRAFT -> insert("작성 중", "ALL", "DRAFT", null, false);
            case SCHEDULED -> insert("게시 예약", "ALL", "PUBLISHED", NOW.plusSeconds(3600), false);
            case PUBLISHED -> insert("게시", "ALL", "PUBLISHED", NOW.minusSeconds(60), false);
            case HIDDEN -> insert("숨김", "ALL", "HIDDEN", NOW.minusSeconds(60), false);
        };
    }

    long insert(String title, String audience, String status, Instant publishAt, boolean pinned) {
        return jdbc.queryForObject("""
                insert into notice (title, body, audience, pinned, operational, status, publish_at, version,
                                    created_at, updated_at)
                values (?, '본문', ?, ?, false, ?, ?, 0, now(), now()) returning id""", Long.class, title, audience,
                pinned, status, publishAt == null ? null : Timestamp.from(publishAt));
    }

    static Map<String, Object> draft() {
        return Map.of("mode", "DRAFT");
    }

    static Map<String, Object> now() {
        return Map.of("mode", "NOW");
    }

    static Map<String, Object> at(Instant at) {
        return Map.of("mode", "SCHEDULED", "at", at.toString());
    }

    /** 올바른 저장 요청. 칸을 바꿔 잘못된 요청을 만든다 */
    static Map<String, Object> form(Map<String, Object> publish) {
        Map<String, Object> form = new LinkedHashMap<>();
        form.put("title", "설 연휴 고객센터 운영 안내");
        form.put("body", "연휴에는 쉽니다.");
        form.put("audience", "ALL");
        form.put("pinned", false);
        form.put("operational", false);
        form.put("publish", publish);
        return form;
    }

    static Map<String, Object> with(Map<String, Object> form, String field, Object value) {
        Map<String, Object> changed = new LinkedHashMap<>(form);
        changed.put(field, value);
        return changed;
    }

    HttpResponse<String> create(Map<String, Object> form) throws Exception {
        return sendJson("POST", ADMIN, bearer(OPERATOR, CONTENT), mapper.writeValueAsString(form));
    }

    JsonNode created(Map<String, Object> form) throws Exception {
        return expectCreated(create(form));
    }

    HttpResponse<String> update(long id, Map<String, Object> form, long version) throws Exception {
        return sendJson("PUT", ADMIN + "/" + id, bearer(OPERATOR, CONTENT),
                mapper.writeValueAsString(with(form, "version", version)));
    }

    HttpResponse<String> hide(long id, long version) throws Exception {
        return changeVisibility(id, "hide", version);
    }

    HttpResponse<String> show(long id, long version) throws Exception {
        return changeVisibility(id, "show", version);
    }

    private HttpResponse<String> changeVisibility(long id, String action, long version) throws Exception {
        return sendJson("POST", ADMIN + "/" + id + "/" + action, bearer(OPERATOR, CONTENT),
                mapper.writeValueAsString(Map.of("version", version)));
    }

    HttpResponse<String> delete(long id, long version) throws Exception {
        return send("DELETE", ADMIN + "/" + id + "?version=" + version, bearer(OPERATOR, CONTENT));
    }

    JsonNode detail(long id) throws Exception {
        return expectOk(get(ADMIN + "/" + id, bearer(OPERATOR, CONTENT)));
    }

    /** 운영자가 올린 사진의 번호 */
    long uploaded(String purpose, long operator) throws Exception {
        return expectCreated(sendFile("/api/admin/images", purpose, TestImages.encode("jpeg", 40, 20),
                bearer(OPERATOR, operator))).get("imageId").asLong();
    }

    static List<String> titles(JsonNode page) {
        return page.get("items").valueStream().map(item -> item.get("title").asString()).toList();
    }

    void expectInvalid(HttpResponse<String> response, String... fields) {
        assertThat(expectError(response, 400, "VALIDATION_FAILED").get("fieldErrors").valueStream()
                .map(error -> error.get("field").asString()).toList()).containsExactlyInAnyOrder(fields);
    }

    void expectProcessed(HttpResponse<String> response, NoticeDisplayStatus current) {
        assertThat(expectError(response, 409, "ALREADY_PROCESSED").at("/details/currentStatus").asString())
                .isEqualTo(current.name());
    }
}
