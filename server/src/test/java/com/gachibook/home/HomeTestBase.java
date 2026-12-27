package com.gachibook.home;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.support.BookingApiTestBase;
import java.net.http.HttpResponse;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import tools.jackson.databind.JsonNode;

/** 배너, 추천, 홈 테스트의 기반. 지금은 2027-01-05 12:00 KST이고 배너와 추천은 회원과 함께 비워진다 */
public abstract class HomeTestBase extends BookingApiTestBase {

    protected static final String HOME = "/api/home";
    protected static final String BANNERS = "/api/admin/banners";
    protected static final String RECOMMENDATIONS = "/api/admin/recommended-programs";
    protected static final String OPTIONS = "/api/admin/program-options";

    protected Staff staff;

    @BeforeEach
    void content() {
        jdbc.sql("truncate notice, notice_image, banner").update();
        staff = staff(Role.CONTENT);
    }

    /** 운영자가 올린 사진. 올리는 절차는 001이 확인하므로 기록을 바로 만든다 */
    protected long newOperatorImage(String purpose, int width, int height) {
        return jdbc.sql("""
                insert into stored_image (storage_key, purpose, content_type, size_bytes, width, height,
                                          uploader_type, uploader_id, resized, created_at)
                values (?, ?, 'image/jpeg', 100, ?, ?, 'OPERATOR', 1, true, now()) returning id""")
                .param("images/" + purpose.toLowerCase() + "/" + UUID.randomUUID() + ".jpg").param(purpose)
                .param(width).param(height).query(Long.class).single();
    }

    /** 공지. 상태는 저장하는 값이다 */
    protected long newNotice(String audience, String status, Instant publishAt) {
        return jdbc.sql("""
                insert into notice (title, body, audience, pinned, operational, status, publish_at, version,
                                    created_at, updated_at)
                values ('연휴 안내', '본문', ?, false, false, ?, ?, 0, now(), now()) returning id""")
                .param(audience).param(status).param(publishAt == null ? null : Timestamp.from(publishAt))
                .query(Long.class).single();
    }

    protected long publishedNotice() {
        return newNotice("ALL", "PUBLISHED", time.instant().minusSeconds(60));
    }

    /** 공개했고 이틀 뒤에 시작하는 신청 가능한 일정이 있는 프로그램 */
    protected long shown(App host, String title) throws Exception {
        return shown(host, EMAIL, title);
    }

    /** @param email 그 호스트의 이메일. 사진은 올린 호스트만 쓸 수 있다 */
    protected long shown(App host, String email, String title) throws Exception {
        long id = published(host, with(with(fullForm(), "title", title),
                "imageIds", List.of(newImage(memberId(email), "PROGRAM"))));
        newSchedule(id, DAY.multipliedBy(2));
        return id;
    }

    /** 어제부터 내일까지 보이는 배너의 저장 요청. 칸을 바꿔 잘못된 요청을 만든다 */
    protected Map<String, Object> bannerForm(String linkType, Long linkId) {
        Map<String, Object> form = new LinkedHashMap<>();
        form.put("imageId", newOperatorImage("BANNER", 2000, 1000));
        form.put("altText", "겨울 공예 클래스 모음");
        form.put("linkType", linkType);
        form.put("linkId", linkId);
        form.put("startsAt", time.instant().minus(DAY).toString());
        form.put("endsAt", time.instant().plus(DAY).toString());
        form.put("displayOrder", 1);
        return form;
    }

    protected JsonNode createdBanner(Map<String, Object> form) throws Exception {
        return expectCreated(staff.post(BANNERS, body(form)));
    }

    protected long newBanner(String linkType, Long linkId) throws Exception {
        return createdBanner(bannerForm(linkType, linkId)).get("id").asLong();
    }

    protected JsonNode banner(long id) throws Exception {
        return expectOk(staff.get(BANNERS + "/" + id));
    }

    protected HttpResponse<String> updateBanner(long id, Map<String, Object> form, long version) throws Exception {
        return staff.put(BANNERS + "/" + id, body(with(form, "version", version)));
    }

    protected Map<String, Object> recommendationForm(long programId) {
        Map<String, Object> form = new LinkedHashMap<>();
        form.put("programId", programId);
        form.put("startsAt", time.instant().minus(DAY).toString());
        form.put("endsAt", time.instant().plus(DAY).toString());
        return form;
    }

    protected HttpResponse<String> recommend(long programId) throws Exception {
        return staff.post(RECOMMENDATIONS, body(recommendationForm(programId)));
    }

    protected long recommended(long programId) throws Exception {
        return expectCreated(recommend(programId)).get("id").asLong();
    }

    protected List<JsonNode> recommendations() throws Exception {
        return expectOk(staff.get(RECOMMENDATIONS)).get("items").valueStream().toList();
    }

    /** 추천 줄의 상태를 순서대로 */
    protected List<String> recommendationStatuses() throws Exception {
        return recommendations().stream().map(item -> item.get("status").asString()).toList();
    }

    protected HttpResponse<String> reorder(List<JsonNode> items) throws Exception {
        return staff.put(RECOMMENDATIONS + "/order", body(Map.of("items", items.stream()
                .map(item -> Map.of("id", item.get("id").asLong(), "version", item.get("version").asLong()))
                .toList())));
    }

    protected JsonNode home() throws Exception {
        return expectOk(get(HOME));
    }

    protected static List<Long> ids(JsonNode items) {
        return items.valueStream().map(item -> item.get("id").asLong()).toList();
    }

    /** 노출 상태가 같고, 노출 중일 때만 홈에 있는지 확인 */
    protected void expectBanner(long id, String status) throws Exception {
        assertThat(banner(id).get("status").asString()).isEqualTo(status);
        assertThat(ids(home().get("banners")).contains(id)).as("홈에 보임").isEqualTo(status.equals("LIVE"));
    }

    protected void setPeriod(String table, long id, Duration start, Duration end) {
        assertThat(jdbc.sql("update " + table + " set starts_at = ?, ends_at = ? where id = ?")
                .param(Timestamp.from(time.instant().plus(start))).param(Timestamp.from(time.instant().plus(end)))
                .param(id).update()).isEqualTo(1);
    }

    protected void change(String sql, Object... params) {
        var statement = jdbc.sql(sql);
        for (Object param : params) {
            statement = statement.param(param);
        }
        assertThat(statement.update()).isEqualTo(1);
    }
}
