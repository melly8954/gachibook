package com.gachibook.notice;

import static com.gachibook.common.security.PrincipalType.MEMBER;
import static org.assertj.core.api.Assertions.assertThat;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/** 손님과 호스트의 공지 조회 (010 C-12, C-13, H-10, research R4) */
class NoticeReadApiTest extends NoticeTestBase {

    // spec 010 시나리오 3
    @Test
    void 호스트_대상_공지는_호스트_센터에만_보인다() throws Exception {
        long all = published("전체 공지");
        long host = insert("호스트 공지", "HOST", "PUBLISHED", NOW, false);

        JsonNode guest = expectOk(get(GUEST));
        assertThat(titles(guest)).containsExactly("전체 공지");
        assertThat(guest.get("totalElements").asInt()).isEqualTo(1);
        expectError(get(GUEST + "/" + host), 404, "NOT_FOUND");

        JsonNode center = expectOk(get(HOST, bearer(MEMBER, HOST_ID)));
        assertThat(center.get("items").valueStream()
                .map(item -> item.get("title").asString() + " " + item.get("audience").asString()).toList())
                .containsExactly("호스트 공지 HOST", "전체 공지 ALL");
        assertThat(center.get("totalElements").asInt()).isEqualTo(2);
        assertThat(expectOk(get(HOST + "/" + host, bearer(MEMBER, HOST_ID))).get("audience").asString())
                .isEqualTo("HOST");
        assertThat(expectOk(get(HOST + "/" + all, bearer(MEMBER, HOST_ID))).get("audience").asString())
                .isEqualTo("ALL");
    }

    @Test
    void 볼_수_없는_공지는_이유와_관계없이_같은_404다() throws Exception {
        List<Long> invisible = List.of(inStatus(NoticeDisplayStatus.DRAFT), inStatus(NoticeDisplayStatus.SCHEDULED),
                inStatus(NoticeDisplayStatus.HIDDEN), 99L);

        for (long id : invisible) {
            JsonNode guest = expectError(get(GUEST + "/" + id), 404, "NOT_FOUND");
            assertThat(guest.get("message").asString()).isEqualTo("찾을 수 없어요.");
            assertThat(guest.get("details").isNull()).isTrue();
            expectError(get(HOST + "/" + id, bearer(MEMBER, HOST_ID)), 404, "NOT_FOUND");
        }
        assertThat(titles(expectOk(get(GUEST)))).isEmpty();
        assertThat(titles(expectOk(get(HOST, bearer(MEMBER, HOST_ID))))).isEmpty();
    }

    @Test
    void 응답의_모양() throws Exception {
        long id = insert("공지", "ALL", "PUBLISHED", NOW, true);

        JsonNode item = expectOk(get(GUEST)).get("items").get(0);
        assertThat(item.propertyNames()).containsExactlyInAnyOrder("id", "title", "pinned", "publishedAt");
        assertThat(item.get("pinned").asBoolean()).isTrue();
        assertThat(item.get("publishedAt").asString()).isEqualTo("2027-03-10T12:00:00+09:00");
        JsonNode detail = expectOk(get(GUEST + "/" + id));
        assertThat(detail.propertyNames())
                .containsExactlyInAnyOrder("id", "title", "pinned", "publishedAt", "body", "images");
        assertThat(detail.get("body").asString()).isEqualTo("본문");
        assertThat(expectOk(get(HOST, bearer(MEMBER, HOST_ID))).get("items").get(0).propertyNames())
                .containsExactlyInAnyOrder("id", "title", "pinned", "publishedAt", "audience");
        assertThat(expectOk(get(HOST + "/" + id, bearer(MEMBER, HOST_ID))).propertyNames())
                .containsExactlyInAnyOrder("id", "title", "pinned", "publishedAt", "body", "images", "audience");
    }

    @Test
    void 고정한_것부터_최신순으로_빠짐없이_이어_부른다() throws Exception {
        List<String> expected = new ArrayList<>();
        // 12건은 고정. 세 건씩 게시 시각이 같음
        for (int i = 24; i >= 0; i--) {
            insert("공지 " + i, "ALL", "PUBLISHED", NOW.minusSeconds(i / 3), i % 2 == 1);
        }
        for (boolean pinned : List.of(true, false)) {
            expected.addAll(jdbc.queryForList("""
                    select title from notice where pinned = ? order by publish_at desc, id desc""", String.class,
                    pinned));
        }

        List<String> read = new ArrayList<>();
        List<Integer> sizes = new ArrayList<>();
        String cursor = null;
        do {
            JsonNode page = expectOk(get(GUEST + (cursor == null ? "" : "?cursor=" + cursor)));
            assertThat(page.get("totalElements").isNull()).isEqualTo(cursor != null);
            if (cursor == null) {
                assertThat(page.get("totalElements").asInt()).isEqualTo(25);
            }
            read.addAll(titles(page));
            sizes.add(titles(page).size());
            cursor = page.get("nextCursor").isNull() ? null : page.get("nextCursor").asString();
        } while (cursor != null);

        assertThat(read).isEqualTo(expected);
        assertThat(sizes).containsExactly(10, 10, 5);
        assertThat(titles(expectOk(get(HOST + "?size=50", bearer(MEMBER, HOST_ID))))).isEqualTo(expected);
    }

    @Test
    void 호스트_센터는_쪽_번호로_나눈다() throws Exception {
        for (int i = 1; i <= 11; i++) {
            insert("공지 " + i, "ALL", "PUBLISHED", NOW.minusSeconds(i), false);
        }

        JsonNode second = expectOk(get(HOST + "?page=2", bearer(MEMBER, HOST_ID)));

        assertThat(titles(second)).containsExactly("공지 11");
        assertThat(second.get("page").asInt()).isEqualTo(2);
        assertThat(second.get("totalPages").asInt()).isEqualTo(2);
        assertThat(titles(expectOk(get(HOST + "?size=20", bearer(MEMBER, HOST_ID))))).hasSize(11);
        expectInvalid(get(HOST + "?size=7", bearer(MEMBER, HOST_ID)), "size");
    }

    @Test
    void 제목에_단어가_모두_있는_것만_찾는다() throws Exception {
        published("설 연휴 고객센터 안내");
        published("추석 연휴 Notice 100%_안내");
        // 기본 본문은 모두 "본문"이다
        assertThat(search("본문")).isEmpty();
        assertThat(search("안내 설")).containsExactly("설 연휴 고객센터 안내");
        assertThat(search("  연휴   안내 ")).hasSize(2);
        assertThat(search("nOTICE")).containsExactly("추석 연휴 Notice 100%_안내");
        assertThat(search("%")).containsExactly("추석 연휴 Notice 100%_안내");
        assertThat(search("_")).containsExactly("추석 연휴 Notice 100%_안내");
        // 자모가 나뉜 "설"
        assertThat(search("\u1109\u1165\u11AF")).containsExactly("설 연휴 고객센터 안내");
        assertThat(search("")).hasSize(2);
        assertThat(search("없는말")).isEmpty();
    }

    @Test
    void 검색어는_100자까지다() throws Exception {
        assertThat(search("가".repeat(100))).isEmpty();
        expectInvalid(get(GUEST + "?keyword=" + encoded("가".repeat(101))), "keyword");
        expectInvalid(get(HOST + "?keyword=" + encoded("가".repeat(101)), bearer(MEMBER, HOST_ID)), "keyword");
        expectError(get(GUEST + "?keyword=%00"), 400, "BAD_REQUEST");
    }

    @ParameterizedTest
    // 차례로 빈 값, Base64가 아님, 모양이 다름, 숫자가 너무 큼
    @ValueSource(strings = {"", "!!", "YWJj", "MXw5OTk5OTk5OTk5OTk5OTk5OTk5fDE"})
    void 읽을_수_없는_커서는_거절한다(String cursor) throws Exception {
        expectError(get(GUEST + "?cursor=" + encoded(cursor)), 400, "BAD_REQUEST");
    }

    @Test
    void 이어_부르는_사이에_올라온_공지_때문에_겹치지_않는다() throws Exception {
        for (int i = 1; i <= 11; i++) {
            insert("공지 " + i, "ALL", "PUBLISHED", NOW.minusSeconds(i), false);
        }
        String cursor = expectOk(get(GUEST)).get("nextCursor").asString();
        Instant later = NOW.plusSeconds(1);
        insert("새 공지", "ALL", "PUBLISHED", later, true);
        clock.setTo(later);

        assertThat(titles(expectOk(get(GUEST + "?cursor=" + cursor)))).containsExactly("공지 11");
    }

    /** 손님 목록과 호스트 목록에서 같은 결과가 나오는지 확인하고 제목을 돌려준다 */
    private List<String> search(String keyword) throws Exception {
        String query = "?keyword=" + encoded(keyword);
        JsonNode guest = expectOk(get(GUEST + query));
        assertThat(guest.get("totalElements").asInt()).isEqualTo(titles(guest).size());
        assertThat(titles(expectOk(get(HOST + query, bearer(MEMBER, HOST_ID))))).isEqualTo(titles(guest));
        return titles(guest);
    }

    private static String encoded(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }
}
