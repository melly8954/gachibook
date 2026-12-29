package com.gachibook.program.search;

import static org.assertj.core.api.Assertions.assertThat;

import java.text.Normalizer;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/** 목록의 조건 (007 FR-001, C-02, research R3, R9, 시나리오 6·7) */
class ProgramSearchFilterTest extends ProgramSearchTestBase {

    private static final String JONGNO = "서울특별시 종로구 세종대로 175";
    private static final String MAPO = "서울특별시 마포구 월드컵북로 400";

    @Test
    void 모든_단어를_포함한_프로그램만_찾는다() throws Exception {
        App host = host();
        long oneDay = titled(host, "목공 원데이 클래스");
        long course = titled(host, "목공 4주 과정");

        assertThat(ids("?keyword=" + encoded("목공 원데이"))).containsExactly(oneDay);
        assertThat(ids("?keyword=" + encoded("  원데  \u3000목 "))).containsExactly(oneDay);
        assertThat(ids("?keyword=" + encoded("목공"))).containsExactlyInAnyOrder(oneDay, course);
        // 제목, 활동명("흙과손"), 소개("물레로 그릇을 만들어요.")에서 단어마다 따로 찾음
        assertThat(ids("?keyword=" + encoded("과정 흙과 그릇을"))).containsExactly(course);
        assertThat(ids("?keyword=" + encoded("과정 없는말"))).isEmpty();
        assertThat(ids("?keyword=" + encoded("  "))).hasSize(2);
    }

    @Test
    void 대소문자를_구분하지_않고_와일드카드는_글자로_찾는다() throws Exception {
        App host = host();
        long clay = titled(host, "Clay_Art 100% 체험");
        titled(host, "ClayXArt 1000 체험");

        assertThat(ids("?keyword=" + encoded("cLAY_art"))).containsExactly(clay);
        assertThat(ids("?keyword=" + encoded("100%"))).containsExactly(clay);
        assertThat(ids("?keyword=" + encoded("clay%체험"))).isEmpty();
    }

    @Test
    void 자모로_나뉘어_적힌_한글도_찾는다() throws Exception {
        String split = Normalizer.normalize("도자기", Normalizer.Form.NFD);
        App host = host();
        long composed = titled(host, "도자기");
        long decomposed = titled(host, split);

        assertThat(ids("?keyword=" + encoded(split))).containsExactlyInAnyOrder(composed, decomposed);
        assertThat(ids("?keyword=" + encoded("도자기"))).containsExactlyInAnyOrder(composed, decomposed);
    }

    @Test
    void 검색어는_100자까지다() throws Exception {
        assertThat(ids("?keyword=" + encoded("가".repeat(100)))).isEmpty();
        expectInvalid(get(SEARCH + "?keyword=" + encoded("가".repeat(101))), "keyword");
    }

    @Test
    void 같은_조건은_하나라도_다른_조건은_모두_맞아야_한다() throws Exception {
        App host = host();
        Map<String, Object> form = fullForm();
        long first = shown(host, with(form, "level", "INTRO"), DAY);
        long second = shown(host, with(fullForm(), "level", "ADVANCED"), DAY);
        long third = shown(host, with(form, "level", "BEGINNER"), DAY);
        long category = (long) form.get("categoryId");
        long other = search("").get("items").valueStream().filter(card -> card.get("id").asLong() == second)
                .findFirst().orElseThrow().at("/category/id").asLong();

        assertThat(ids("?categoryId=" + category)).containsExactlyInAnyOrder(first, third);
        assertThat(ids("?categoryId=" + category + "&categoryId=" + other)).hasSize(3);
        assertThat(ids("?level=INTRO&level=ADVANCED")).containsExactlyInAnyOrder(first, second);
        assertThat(ids("?level=INTRO&level=ADVANCED&categoryId=" + category)).containsExactly(first);
        assertThat(ids("?categoryId=0")).isEmpty();
    }

    @Test
    void 가격_구간의_하한은_포함하고_상한은_포함하지_않는다() throws Exception {
        App host = host();
        long below = priced(host, 29999);
        long lower = priced(host, 30000);
        long upper = priced(host, 50000);
        long high = priced(host, 100000);

        assertThat(ids("?priceRangeId=" + range(30000))).containsExactly(lower);
        assertThat(ids("?priceRangeId=" + range(1) + "&priceRangeId=" + range(50000)))
                .containsExactlyInAnyOrder(below, upper);
        // 상한이 없는 구간
        assertThat(ids("?priceRangeId=" + range(100000))).containsExactly(high);
        assertThat(ids("?priceRangeId=0")).isEmpty();
    }

    @Test
    void 시도와_시군구로_거른다() throws Exception {
        App host = host();
        long jongno = shown(host, with(fullForm(), "roadAddress", JONGNO), DAY);
        long mapo = shown(host, with(fullForm(), "roadAddress", MAPO), DAY);
        long bundang = shown(host, fullForm(), DAY);
        long sejong = shown(host, with(fullForm(), "roadAddress", SEJONG), DAY);

        assertThat(ids("?sido=11")).containsExactlyInAnyOrder(jongno, mapo);
        assertThat(ids("?sido=36")).containsExactly(sejong);
        assertThat(ids("?regionCode=11440&regionCode=41135")).containsExactlyInAnyOrder(mapo, bundang);
        // 여러 시·도를 함께 고르고, 시·군·구를 고른 시·도는 고른 곳만 찾음
        assertThat(ids("?sido=36&sido=41")).containsExactlyInAnyOrder(sejong, bundang);
        assertThat(ids("?sido=11&regionCode=11440&sido=36")).containsExactlyInAnyOrder(mapo, sejong);
        for (String none : new String[] {"?sido=1", "?sido=%25", "?sido=99", "?regionCode=11", "?sido=11&regionCode=11999", "?regionCode=99999"}) {
            assertThat(ids(none)).as(none).isEmpty();
        }
    }

    @Test
    void 예약_가능한_것만_보면_모두_마감된_프로그램이_빠진다() throws Exception {
        App host = host();
        long closed = shown(host, fullForm(), HOUR);
        long open = shown(host, fullForm(), DAY.multipliedBy(9));

        JsonNode bookable = search("?bookableOnly=true");
        assertThat(idsOf(bookable)).containsExactly(open);
        assertThat(bookable.get("totalElements").asLong()).isEqualTo(1);
        JsonNode all = search("?bookableOnly=false");
        assertThat(idsOf(all)).containsExactly(open, closed);
        assertThat(texts(all.get("items").get(1).get("badges"))).containsExactly("CLOSED");
    }

    @ParameterizedTest
    @ValueSource(strings = {"categoryId=a", "level=NONE", "type=NONE", "hostId=a", "size=a", "priceRangeId=a", "bookableOnly=a", "keyword=%00",
            "sido=%00&sido=11", "regionCode=%00&regionCode=11440"})
    void 읽을_수_없는_값은_거절한다(String query) throws Exception {
        expectError(get(SEARCH + "?" + query), 400, "BAD_REQUEST");
    }

    @Test
    void 호스트와_유형으로_거른다() throws Exception {
        App host = host();
        long course = shown(host, fullForm(), DAY);
        long single = shown(host, with(fullForm(), "type", "SINGLE"), DAY);
        long hostId = view(course).at("/host/id").asLong();

        assertThat(ids("?hostId=" + hostId)).containsExactlyInAnyOrder(course, single);
        assertThat(ids("?hostId=" + hostId + 1)).isEmpty();
        assertThat(ids("?type=SINGLE")).containsExactly(single);
        assertThat(ids("?type=SINGLE&type=COURSE")).hasSize(2);
    }

    @Test
    void 웹은_열두_개씩_부르고_다른_개수는_거절한다() throws Exception {
        App host = host();
        for (int i = 0; i < 13; i++) {
            shown(host, fullForm(), DAY);
        }

        assertThat(ids("")).hasSize(10);
        JsonNode page = search("?size=12");
        assertThat(idsOf(page)).hasSize(12);
        assertThat(ids("?size=12&cursor=" + page.get("nextCursor").asString())).hasSize(1);
        expectInvalid(get(SEARCH + "?size=11"), "size");
    }

    private JsonNode view(long id) throws Exception {
        return expectOk(get(SEARCH + "/" + id));
    }

    private long priced(App host, int price) throws Exception {
        return shown(host, with(fullForm(), "price", price), DAY);
    }

    // 다른 테스트가 비울 수 있는 기준 데이터라 없으면 만듦
    private long range(int lower) {
        Map<Integer, Integer> uppers = Map.of(1, 30000, 30000, 50000, 50000, 100000);
        return jdbc.sql("select id from price_range where lower_bound = ?").param(lower).query(Long.class).optional()
                .orElseGet(() -> jdbc.sql("""
                        insert into price_range (lower_bound, upper_bound, display_order, version, created_at,
                                                 updated_at)
                        values (?, ?, 100, 0, now(), now()) returning id""")
                        .param(lower).param(uppers.get(lower)).query(Long.class).single());
    }
}
