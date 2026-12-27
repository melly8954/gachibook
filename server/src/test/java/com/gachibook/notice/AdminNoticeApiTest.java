package com.gachibook.notice;

import static com.gachibook.common.security.PrincipalType.OPERATOR;
import static com.gachibook.notice.NoticeDisplayStatus.DRAFT;
import static com.gachibook.notice.NoticeDisplayStatus.HIDDEN;
import static com.gachibook.notice.NoticeDisplayStatus.PUBLISHED;
import static com.gachibook.notice.NoticeDisplayStatus.SCHEDULED;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import tools.jackson.databind.JsonNode;

/** 공지 관리 (010 A-18, A-19, home-api 3장) */
class AdminNoticeApiTest extends NoticeTestBase {

    @Test
    void 작성_중으로_등록하면_게시_시각이_없다() throws Exception {
        JsonNode created = created(with(with(form(draft()), "pinned", true), "operational", true));

        assertThat(created.propertyNames()).containsExactlyInAnyOrder("id", "title", "body", "images", "audience",
                "pinned", "operational", "status", "publishAt", "notifyDue", "notifiedAt", "version");
        assertThat(created.get("title").asString()).isEqualTo("설 연휴 고객센터 운영 안내");
        assertThat(created.get("body").asString()).isEqualTo("연휴에는 쉽니다.");
        assertThat(created.get("audience").asString()).isEqualTo("ALL");
        assertThat(created.get("pinned").asBoolean()).isTrue();
        assertThat(created.get("operational").asBoolean()).isTrue();
        assertThat(created.get("status").asString()).isEqualTo("DRAFT");
        assertThat(created.get("publishAt").isNull()).isTrue();
        assertThat(detail(created.get("id").asLong())).isEqualTo(created);
    }

    @Test
    void 지금_게시하거나_게시를_예약한다() throws Exception {
        JsonNode published = created(form(now()));
        assertThat(published.get("status").asString()).isEqualTo("PUBLISHED");
        assertThat(published.get("publishAt").asString()).isEqualTo("2027-03-10T12:00:00+09:00");

        JsonNode scheduled = created(form(at(NOW.plusSeconds(3600))));
        assertThat(scheduled.get("status").asString()).isEqualTo("SCHEDULED");
        assertThat(scheduled.get("publishAt").asString()).isEqualTo("2027-03-10T13:00:00+09:00");
    }

    @Test
    void 게시_전에는_내용과_게시_방법을_바꾼다() throws Exception {
        long id = created(form(draft())).get("id").asLong();

        JsonNode scheduled = expectOk(update(id, with(form(at(NOW.plusSeconds(60))), "title", "고친 제목"), 0));
        assertThat(scheduled.get("title").asString()).isEqualTo("고친 제목");
        assertThat(scheduled.get("status").asString()).isEqualTo("SCHEDULED");
        assertThat(scheduled.get("version").asLong()).isEqualTo(1);
        JsonNode draft = expectOk(update(id, form(draft()), 1));
        assertThat(draft.get("status").asString()).isEqualTo("DRAFT");
        assertThat(draft.get("publishAt").isNull()).isTrue();
        assertThat(expectOk(update(id, form(now()), 2)).get("status").asString()).isEqualTo("PUBLISHED");
    }

    @ParameterizedTest
    @EnumSource(names = {"PUBLISHED", "HIDDEN"})
    void 게시한_뒤에는_내용만_고치고_게시_시각은_그대로다(NoticeDisplayStatus status) throws Exception {
        long id = inStatus(status);
        String publishAt = detail(id).get("publishAt").asString();

        JsonNode updated = expectOk(update(id, with(with(form(null), "audience", "HOST"), "pinned", true), 0));

        assertThat(updated.get("body").asString()).isEqualTo("연휴에는 쉽니다.");
        assertThat(updated.get("audience").asString()).isEqualTo("HOST");
        assertThat(updated.get("pinned").asBoolean()).isTrue();
        assertThat(updated.get("status").asString()).isEqualTo(status.name());
        assertThat(updated.get("publishAt").asString()).isEqualTo(publishAt);
    }

    @Test
    void 숨겼다_다시_보여도_게시_시각은_그대로다() throws Exception {
        long id = inStatus(PUBLISHED);
        String publishAt = detail(id).get("publishAt").asString();
        clock.advance(Duration.ofHours(1));

        assertThat(expectOk(hide(id, 0)).get("status").asString()).isEqualTo("HIDDEN");
        JsonNode shown = expectOk(show(id, 1));

        assertThat(shown.get("status").asString()).isEqualTo("PUBLISHED");
        assertThat(shown.get("publishAt").asString()).isEqualTo(publishAt);
        assertThat(shown.get("version").asLong()).isEqualTo(2);
    }

    @ParameterizedTest
    @EnumSource(names = {"DRAFT", "SCHEDULED"})
    void 게시_전_공지만_지운다(NoticeDisplayStatus status) throws Exception {
        long id = inStatus(status);

        assertThat(expectOk(delete(id, 0)).isNull()).isTrue();

        expectError(get(ADMIN + "/" + id, bearer(OPERATOR, CONTENT)), 404, "NOT_FOUND");
    }

    @Test
    void 상태에_맞지_않는_처리는_지금_상태를_알려_준다() throws Exception {
        for (NoticeDisplayStatus status : List.of(PUBLISHED, HIDDEN)) {
            long id = inStatus(status);
            expectProcessed(delete(id, 0), status);
            for (Map<String, Object> publish : List.of(draft(), now(), at(NOW.plusSeconds(60)))) {
                expectProcessed(update(id, form(publish), 0), status);
            }
        }
        for (NoticeDisplayStatus status : List.of(DRAFT, SCHEDULED, HIDDEN)) {
            expectProcessed(hide(inStatus(status), 0), status);
        }
        for (NoticeDisplayStatus status : List.of(DRAFT, SCHEDULED, PUBLISHED)) {
            expectProcessed(show(inStatus(status), 0), status);
        }
    }

    @Test
    void 화면에서_본_버전이_다르면_바꾸지_않는다() throws Exception {
        long published = inStatus(PUBLISHED);
        long hidden = inStatus(HIDDEN);
        long draft = inStatus(DRAFT);

        expectError(update(published, form(null), 9), 409, "CONFLICT_MODIFIED");
        expectError(hide(published, 9), 409, "CONFLICT_MODIFIED");
        expectError(show(hidden, 9), 409, "CONFLICT_MODIFIED");
        expectError(delete(draft, 9), 409, "CONFLICT_MODIFIED");
        assertThat(detail(published).get("status").asString()).isEqualTo("PUBLISHED");
        assertThat(detail(published).get("title").asString()).isEqualTo("게시");
        assertThat(detail(hidden).get("status").asString()).isEqualTo("HIDDEN");
        detail(draft);
    }

    @Test
    void 버전도_상태도_맞지_않으면_상태를_먼저_알린다() throws Exception {
        long published = inStatus(PUBLISHED);

        expectProcessed(delete(published, 9), PUBLISHED);
        expectProcessed(update(published, form(now()), 9), PUBLISHED);
        expectProcessed(show(published, 9), PUBLISHED);
        expectProcessed(hide(inStatus(HIDDEN), 9), HIDDEN);
    }

    // 010 research R10
    @Test
    void 제목은_앞뒤_공백을_빼고_NFC로_1자부터_100자까지다() throws Exception {
        expectInvalid(create(with(form(draft()), "title", " \n ")), "title");
        expectInvalid(create(with(form(draft()), "title", null)), "title");
        expectInvalid(create(with(form(draft()), "title", "가".repeat(101))), "title");

        assertThat(created(with(form(draft()), "title", "  " + "가".repeat(100) + "  ")).get("title").asString())
                .isEqualTo("가".repeat(100));
        // 자모가 나뉜 "가"
        assertThat(created(with(form(draft()), "title", "\u1100\u1161".repeat(100))).get("title").asString())
                .isEqualTo("가".repeat(100));
    }

    @Test
    void 본문은_비울_수_없고_50000자까지다() throws Exception {
        expectInvalid(create(with(form(draft()), "body", " \n ")), "body");
        expectInvalid(create(with(form(draft()), "body", "가".repeat(50_001))), "body");
        created(with(form(draft()), "body", "가".repeat(50_000)));
    }

    @Test
    void 빠진_칸을_모두_알려_준다() throws Exception {
        expectInvalid(create(Map.of()), "title", "body", "audience", "pinned", "operational");
        long id = inStatus(DRAFT);
        expectInvalid(update(id, form(null), 0), "publish");
        expectInvalid(create(form(null)), "publish");
        expectInvalid(create(form(Map.of())), "publish.mode");
        expectInvalid(create(form(Map.of("mode", "SCHEDULED"))), "publish.at");
        expectInvalid(sendJson("PUT", ADMIN + "/" + id, bearer(OPERATOR, CONTENT),
                mapper.writeValueAsString(form(draft()))), "version");
        expectInvalid(sendJson("POST", ADMIN + "/" + id + "/hide", bearer(OPERATOR, CONTENT), "{}"), "version");
    }

    @Test
    void 게시_예약은_지금보다_뒤여야_한다() throws Exception {
        long id = inStatus(DRAFT);

        for (Instant past : List.of(NOW.minusSeconds(1), NOW)) {
            expectInvalid(create(form(at(past))), "publish.at");
            expectInvalid(update(id, form(at(past)), 0), "publish.at");
        }
        // DB가 담을 수 없는 먼 시각
        expectInvalid(create(form(Map.of("mode", "SCHEDULED", "at", "+999999-01-01T00:00:00Z"))), "publish.at");
        assertThat(detail(id).get("status").asString()).isEqualTo("DRAFT");
        created(form(at(NOW.plusSeconds(1))));
    }

    @Test
    void 없는_공지는_404다() throws Exception {
        expectError(get(ADMIN + "/99", bearer(OPERATOR, CONTENT)), 404, "NOT_FOUND");
        expectError(update(99, form(draft()), 0), 404, "NOT_FOUND");
        expectError(hide(99, 0), 404, "NOT_FOUND");
        expectError(show(99, 0), 404, "NOT_FOUND");
        expectError(delete(99, 0), 404, "NOT_FOUND");
    }

    @Test
    void 목록은_작성_중을_맨_앞에_두고_게시_시각_최신순이다() throws Exception {
        insert("지난주", "ALL", "PUBLISHED", NOW.minus(Duration.ofDays(7)), true);
        insert("작성 중 1", "ALL", "DRAFT", null, false);
        insert("어제 숨김", "HOST", "HIDDEN", NOW.minus(Duration.ofDays(1)), false);
        insert("내일", "ALL", "PUBLISHED", NOW.plus(Duration.ofDays(1)), false);
        insert("작성 중 2", "ALL", "DRAFT", null, false);

        JsonNode page = list("");

        assertThat(titles(page)).containsExactly("작성 중 2", "작성 중 1", "내일", "어제 숨김", "지난주");
        assertThat(page.get("items").get(0).propertyNames()).containsExactlyInAnyOrder("id", "title", "audience",
                "pinned", "operational", "status", "publishAt", "notifyDue", "notifiedAt", "version");
        assertThat(page.get("items").valueStream().map(item -> item.get("status").asString()).toList())
                .containsExactly("DRAFT", "DRAFT", "SCHEDULED", "HIDDEN", "PUBLISHED");
        assertThat(titles(list("?sort=publishAt,asc")))
                .containsExactly("작성 중 2", "작성 중 1", "지난주", "어제 숨김", "내일");
        expectInvalid(get(ADMIN + "?sort=title,asc", bearer(OPERATOR, CONTENT)), "sort");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            ?status=DRAFT                    | 작성 중
            ?status=SCHEDULED                | 게시 예약
            ?status=PUBLISHED                | 호스트 안내, 게시
            ?status=HIDDEN                   | 숨김
            ?audience=HOST                   | 호스트 안내
            ?audience=ALL&status=PUBLISHED   | 게시
            ?operational=true                | 호스트 안내
            ?operational=false&status=HIDDEN | 숨김
            ?keyword=%EA%B2%8C%EC%8B%9C      | 게시 예약, 게시
            ?audience=HOST&status=DRAFT      | ''
            """)
    void 조건에_맞는_것만_보인다(String query, String expected) throws Exception {
        for (NoticeDisplayStatus status : NoticeDisplayStatus.values()) {
            inStatus(status);
        }
        long host = insert("호스트 안내", "HOST", "PUBLISHED", NOW, false);
        jdbc.update("update notice set operational = true where id = ?", host);

        JsonNode page = list(query);

        assertThat(String.join(", ", titles(page))).isEqualTo(expected);
        assertThat(page.get("totalElements").asInt()).isEqualTo(titles(page).size());
    }

    @Test
    void 쪽을_나눈다() throws Exception {
        for (int i = 1; i <= 11; i++) {
            insert("공지 " + i, "ALL", "PUBLISHED", NOW.minusSeconds(i), false);
        }

        JsonNode second = list("?page=2");

        assertThat(titles(second)).containsExactly("공지 11");
        assertThat(second.get("page").asInt()).isEqualTo(2);
        assertThat(second.get("totalPages").asInt()).isEqualTo(2);
        assertThat(second.get("totalElements").asInt()).isEqualTo(11);
    }

    private JsonNode list(String query) throws Exception {
        return expectOk(get(ADMIN + query, bearer(OPERATOR, CONTENT)));
    }
}
