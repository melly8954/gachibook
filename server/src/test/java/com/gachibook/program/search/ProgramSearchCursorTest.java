package com.gachibook.program.search;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/** 정렬과 이어 불러오기 (007 research R4) */
class ProgramSearchCursorTest extends ProgramSearchTestBase {

    @Test
    void 네_정렬_모두_끝까지_빠지거나_겹치지_않는다() throws Exception {
        App host = host();
        Map<String, Object> form = fullForm();
        List<Long> created = new ArrayList<>();
        // 같은 값이 여러 쪽에 걸치게 함. 0은 마감된 일정
        for (int i = 0; i < 25; i++) {
            created.add(shown(host, with(form, "price", 1000 * (i % 2)),
                    i % 3 == 0 ? HOUR : DAY.multipliedBy(2 + i % 2)));
            if (i % 12 == 0) {
                time.advance(HOUR.dividedBy(60));
            }
        }

        for (String sort : List.of("schedule,asc", "publishedAt,desc", "price,asc", "price,desc")) {
            List<JsonNode> cards = all(sort, () -> { });

            assertThat(cards.stream().map(card -> card.get("id").asLong())).as(sort)
                    .containsExactlyInAnyOrderElementsOf(created);
            assertOrdered(sort, cards);
        }
    }

    @Test
    void 이어_부르는_사이에_마감되어도_빠지지_않는다() throws Exception {
        App host = host();
        Map<String, Object> form = fullForm();
        List<Long> created = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            created.add(shown(host, form, DAY.plus(HOUR.multipliedBy(1 + i))));
        }

        List<JsonNode> cards = all("schedule,asc", () -> time.advance(HOUR.multipliedBy(13)));

        assertThat(cards.stream().map(card -> card.get("id").asLong()).distinct())
                .containsExactlyInAnyOrderElementsOf(created);
    }

    @Test
    void 한_쪽에_딱_맞으면_다음이_없다() throws Exception {
        App host = host();
        Map<String, Object> form = fullForm();
        for (int i = 0; i < 10; i++) {
            shown(host, form, DAY);
        }

        JsonNode page = search("");

        assertThat(page.get("items")).hasSize(10);
        assertThat(page.get("nextCursor").isNull()).isTrue();
        assertThat(page.get("totalElements").asLong()).isEqualTo(10);
    }

    @ParameterizedTest
    @ValueSource(strings = {"!!", "", "price,asc", "schedule,asc|1|1", "schedule,asc|2|1|1", "schedule,asc|1|a|1",
            "schedule,asc|1|-1|1", "schedule,asc|1|99999999999999999999|1", "none|1|1|1", "publishedAt,desc|1|1|1"})
    void 읽을_수_없거나_정렬이_다른_커서는_거절한다(String content) throws Exception {
        String cursor = content.equals("!!") ? encoded(content) : Base64.getUrlEncoder().withoutPadding()
                .encodeToString(content.getBytes(StandardCharsets.UTF_8));

        expectError(get(SEARCH + "?cursor=" + cursor), 400, "BAD_REQUEST");
    }

    @Test
    void 가격_커서의_값이_가격의_범위를_넘으면_거절한다() throws Exception {
        String cursor = Base64.getUrlEncoder()
                .encodeToString("price,asc|1|2147483648|1".getBytes(StandardCharsets.UTF_8));

        expectError(get(SEARCH + "?sort=price,asc&cursor=" + encoded(cursor)), 400, "BAD_REQUEST");
    }

    @ParameterizedTest
    @ValueSource(strings = {"title,asc", "price", "publishedAt,asc", ""})
    void 없는_정렬은_거절한다(String sort) throws Exception {
        expectInvalid(get(SEARCH + "?sort=" + sort), "sort");
    }

    private interface Step {
        void run() throws Exception;
    }

    private List<JsonNode> all(String sort, Step afterFirst) throws Exception {
        JsonNode page = search("?sort=" + sort);
        assertThat(page.get("items")).hasSize(10);
        assertThat(page.get("totalElements").asLong()).isEqualTo(25);
        List<JsonNode> cards = new ArrayList<>(page.get("items").valueStream().toList());
        afterFirst.run();
        while (!page.get("nextCursor").isNull()) {
            page = search("?sort=" + sort + "&cursor=" + encoded(page.get("nextCursor").asString()));
            assertThat(page.get("totalElements").isNull()).isTrue();
            cards.addAll(page.get("items").valueStream().toList());
            assertThat(cards).hasSizeLessThan(60);
        }
        return cards;
    }

    private void assertOrdered(String sort, List<JsonNode> cards) {
        for (int i = 1; i < cards.size(); i++) {
            JsonNode before = cards.get(i - 1);
            JsonNode after = cards.get(i);
            int order = keyOf(sort, before).compareTo(keyOf(sort, after));
            if (sort.endsWith("desc")) {
                order = -order;
            }
            assertThat(order).as(sort + " " + i).isLessThanOrEqualTo(0);
            if (order == 0) {
                assertThat(before.get("id").asLong()).as(sort + " " + i).isGreaterThan(after.get("id").asLong());
            }
        }
    }

    private String keyOf(String sort, JsonNode card) {
        return switch (sort) {
            case "schedule,asc" -> (card.at("/schedule/status").asString().equals("OPEN") ? "0" : "1")
                    + card.at("/schedule/firstStartAt").asString();
            case "publishedAt,desc" -> programValue(card.get("id").asLong(), "first_published_at",
                    java.sql.Timestamp.class).toInstant().toString();
            default -> "%010d".formatted(card.get("price").asInt());
        };
    }
}
