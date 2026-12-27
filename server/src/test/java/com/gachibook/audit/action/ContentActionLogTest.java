package com.gachibook.audit.action;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.home.HomeTestBase;
import com.gachibook.support.AuditLogs;
import com.gachibook.support.AuditLogs.ActionLog;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 배너, 추천, 공지의 작업 기록 (012 FR-001). 지금은 2027-01-05 12:00 KST다 */
class ContentActionLogTest extends HomeTestBase {

    private static final String NOTICES = "/api/admin/notices";

    private AuditLogs logs;

    @BeforeEach
    void logs() {
        logs = new AuditLogs(jdbc);
    }

    @Test
    void 배너의_등록과_수정과_삭제를_남긴다() throws Exception {
        long program = shown(host(), "물레 체험");
        Map<String, Object> form = bannerForm("PROGRAM", program);
        Object image = form.get("imageId");
        JsonNode created = createdBanner(form);
        long id = created.get("id").asLong();
        expect("BANNER_CREATED", id, "겨울 공예 클래스 모음", "이미지 번호: - → " + image,
                "이미지 설명 문구: - → 겨울 공예 클래스 모음", "연결 대상: - → 프로그램: 물레 체험",
                "노출 시작: - → 2027-01-04 12:00", "노출 끝: - → 2027-01-06 12:00", "순서: - → 1");

        Map<String, Object> changed = with(with(with(form, "endsAt", "2027-01-31T15:00:00Z"), "linkType", "NONE"),
                "linkId", null);
        JsonNode updated = expectOk(updateBanner(id, changed, created.get("version").asLong()));
        expect("BANNER_UPDATED", id, "겨울 공예 클래스 모음", "연결 대상: 프로그램: 물레 체험 → 없음",
                "노출 끝: 2027-01-06 12:00 → 2027-02-01 00:00");

        updated = expectOk(updateBanner(id, changed, updated.get("version").asLong()));
        expect("BANNER_UPDATED", id, "겨울 공예 클래스 모음");

        expectOk(staff.delete(BANNERS + "/" + id + "?version=" + updated.get("version").asLong()));
        expect("BANNER_DELETED", id, "겨울 공예 클래스 모음", "이미지 번호: " + image + " → -",
                "이미지 설명 문구: 겨울 공예 클래스 모음 → -", "연결 대상: 없음 → -",
                "노출 시작: 2027-01-04 12:00 → -", "노출 끝: 2027-02-01 00:00 → -", "순서: 1 → -");
        assertThat(logs.actionsOf(staff.id())).hasSize(4);
    }

    @Test
    void 추천의_처리를_남긴다() throws Exception {
        App host = host();
        long first = recommended(shown(host, "물레 체험"));
        expect("RECOMMENDATION_CREATED", first, "물레 체험", "프로그램: - → 물레 체험",
                "노출 시작: - → 2027-01-04 12:00", "노출 끝: - → 2027-01-06 12:00");
        long second = recommended(shown(host, "접시 만들기"));

        JsonNode seen = recommendations().getFirst();
        expectOk(staff.put(RECOMMENDATIONS + "/" + first, body(Map.of("startsAt", "2027-01-04T03:00:00Z", "endsAt",
                "2027-01-31T15:00:00Z", "version", seen.get("version").asLong()))));
        expect("RECOMMENDATION_UPDATED", first, "물레 체험", "노출 끝: 2027-01-06 12:00 → 2027-02-01 00:00");

        expectOk(reorder(recommendations().reversed()));
        expect("RECOMMENDATION_REORDERED", null, "전체", "순서: 물레 체험, 접시 만들기 → 접시 만들기, 물레 체험");

        long version = recommendations().getFirst().get("version").asLong();
        expectOk(staff.delete(RECOMMENDATIONS + "/" + second + "?version=" + version));
        expect("RECOMMENDATION_DELETED", second, "접시 만들기", "프로그램: 접시 만들기 → -",
                "노출 시작: 2027-01-04 12:00 → -", "노출 끝: 2027-01-06 12:00 → -");
        assertThat(logs.actionsOf(staff.id())).hasSize(5);
    }

    @Test
    void 공지의_처리는_본문_전체를_남긴다() throws Exception {
        JsonNode created = expectCreated(staff.post(NOTICES, body(notice("연휴 안내", "처음 본문",
                Map.of("mode", "DRAFT")))));
        long id = created.get("id").asLong();
        String path = NOTICES + "/" + id;
        expect("NOTICE_CREATED", id, "연휴 안내", "제목: - → 연휴 안내", "대상: - → 전체", "상단 고정: - → 아니요",
                "운영 안내: - → 아니요", "상태: - → 작성 중", "게시 시각: - → 없음", "본문: - → 처음 본문");

        Map<String, Object> form = with(with(notice("연휴 안내", "고친 본문\n둘째 줄", Map.of("mode", "NOW")), "pinned", true),
                "audience", "HOST");
        JsonNode published = expectOk(staff.put(path, body(with(form, "version", created.get("version").asLong()))));
        expect("NOTICE_UPDATED", id, "연휴 안내", "대상: 전체 → 호스트 대상", "상단 고정: 아니요 → 예",
                "상태: 작성 중 → 게시", "게시 시각: 없음 → 2027-01-05 12:00", "본문: 처음 본문 → 고친 본문\n둘째 줄");

        JsonNode hidden = expectOk(staff.post(path + "/hide", version(published)));
        expect("NOTICE_HIDDEN", id, "연휴 안내", "상태: 게시 → 숨김");
        expectOk(staff.post(path + "/show", version(hidden)));
        expect("NOTICE_SHOWN", id, "연휴 안내", "상태: 숨김 → 게시");
        assertThat(logs.actionsOf(staff.id())).hasSize(4);
    }

    @Test
    void 게시_전_공지의_삭제를_남긴다() throws Exception {
        JsonNode created = expectCreated(staff.post(NOTICES, body(notice("예약 공지", "본문",
                Map.of("mode", "SCHEDULED", "at", "2027-01-10T00:00:00Z")))));

        expectOk(staff.delete(NOTICES + "/" + created.get("id").asLong() + "?version="
                + created.get("version").asLong()));

        expect("NOTICE_DELETED", created.get("id").asLong(), "예약 공지", "제목: 예약 공지 → -", "대상: 전체 → -",
                "상단 고정: 아니요 → -", "운영 안내: 아니요 → -", "상태: 게시 예약 → -",
                "게시 시각: 2027-01-10 09:00 → -", "본문: 본문 → -");
    }

    @Test
    void 거절된_변경은_남기지_않는다() throws Exception {
        long banner = jdbc.sql("""
                insert into banner (image_id, alt_text, link_type, starts_at, ends_at, display_order, version,
                                    created_at, updated_at)
                values (?, '배너', 'NONE', now(), now() + interval '1 day', 1, 3, now(), now()) returning id""")
                .param(newOperatorImage("BANNER", 2000, 1000)).query(Long.class).single();
        // CSRF 쿠키를 먼저 받아 둠
        expectOk(staff.get(BANNERS));
        expectError(updateBanner(banner, bannerForm("NONE", null), 2), 409, "CONFLICT_MODIFIED");
        expectError(staff.post(BANNERS, body(bannerForm("PROGRAM", 0L))), 400, "VALIDATION_FAILED");
        expectError(staff.delete(BANNERS + "/" + banner + "?version=2"), 409, "CONFLICT_MODIFIED");
        expectError(recommend(0), 400, "VALIDATION_FAILED");
        long notice = publishedNotice();
        expectError(staff.delete(NOTICES + "/" + notice + "?version=0"), 409, "ALREADY_PROCESSED");
        expectError(staff.post(NOTICES + "/" + notice + "/hide", "{\"version\":9}"), 409, "CONFLICT_MODIFIED");
        expectError(staff.post(NOTICES + "/" + notice + "/show", "{\"version\":0}"), 409, "ALREADY_PROCESSED");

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

    private static Map<String, Object> notice(String title, String body, Map<String, Object> publish) {
        Map<String, Object> form = new LinkedHashMap<>();
        form.put("title", title);
        form.put("body", body);
        form.put("audience", "ALL");
        form.put("pinned", false);
        form.put("operational", false);
        form.put("publish", publish);
        return form;
    }

    private static String version(JsonNode seen) {
        return "{\"version\":%d}".formatted(seen.get("version").asLong());
    }
}
