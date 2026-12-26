package com.gachibook.program.search;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/** 손님에게 보이는 프로그램 (007 FR-001, SC-001, 시나리오 1~3) */
class ProgramSearchVisibilityTest extends ProgramSearchTestBase {

    @ParameterizedTest
    @ValueSource(strings = {"", "?sort=schedule,asc", "?sort=publishedAt,desc", "?sort=price,asc", "?sort=price,desc",
            "?keyword=a", "?dateFrom=2027-01-01", "?sido=41", "?regionCode=41135", "?level=BEGINNER"})
    void 보이는_조건을_어긴_프로그램은_어떤_정렬과_조건에도_나오지_않는다(String query) throws Exception {
        App host = host();
        Map<String, Object> form = with(fullForm(), "title", "a");
        long visible = shown(host, form, DAY.multipliedBy(2));
        hiddenPrograms(host);

        JsonNode page = search(query);

        assertThat(idsOf(page)).containsExactly(visible);
        assertThat(page.get("totalElements").asLong()).isEqualTo(1);
        assertThat(page.get("nextCursor").isNull()).isTrue();
    }

    @Test
    void 보이지_않는_프로그램만_있으면_지역도_없다() throws Exception {
        hiddenPrograms(host());

        assertThat(search("").get("totalElements").asLong()).isZero();
        assertThat(expectOk(get(REGIONS)).get("items")).isEmpty();
    }

    private void hiddenPrograms(App host) throws Exception {
        Map<String, Object> form = with(fullForm(), "title", "a 숨김");
        newSchedule(created(host, form), DAY);
        expectOk(unpublish(host, shown(host, form, DAY)));
        hideByOperator(shown(host, form, DAY), "사유");
        long deleted = shown(host, form, DAY);
        expectOk(unpublish(host, deleted));
        expectOk(delete(host, deleted));
        Map<String, Object> hiddenCategory = with(form, "categoryId", newCategory());
        shown(host, hiddenCategory, DAY);
        hideCategory((long) hiddenCategory.get("categoryId"));
        shown(host, form);
        cancelSchedule(newSchedule(shown(host, form), DAY));
        // 과정형의 첫 회차만 시작한 것과 지금 시작하는 것
        newSchedule(shown(host, form), HOUR.negated(), DAY);
        shown(host, form, HOUR.multipliedBy(0));
    }
}
