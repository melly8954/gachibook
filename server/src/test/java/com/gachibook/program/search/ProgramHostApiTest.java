package com.gachibook.program.search;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 조건으로 걸 수 있는 호스트 (007 program-search-api 4장) */
class ProgramHostApiTest extends ProgramSearchTestBase {

    private static final String HOSTS = "/api/program-hosts";

    @Test
    void 목록에_나올_프로그램이_있는_호스트만_활동명으로_찾는다() throws Exception {
        shown(host(), fullForm(), DAY);
        shown(approvedHost("b@example.com", "나무와 손끝"), formOf("b@example.com"), DAY);
        // 일정이 없어 목록에 나오지 않음
        published(approvedHost("c@example.com", "손뜨개방"), formOf("c@example.com"));

        assertThat(names("?keyword=" + encoded("손"))).containsExactly("나무와 손끝", "흙과손");
        assertThat(names("?keyword=" + encoded(" 손끝  나무 "))).containsExactly("나무와 손끝");
        assertThat(names("?keyword=" + encoded("없는말"))).isEmpty();
    }

    @Test
    void 번호로_활동명을_얻는다() throws Exception {
        shown(host(), fullForm(), DAY);
        JsonNode found = expectOk(get(HOSTS + "?keyword=" + encoded("흙"))).at("/items/0");

        assertThat(found.propertyNames()).containsExactlyInAnyOrder("id", "activityName");
        assertThat(names("?id=" + found.get("id").asLong())).containsExactly("흙과손");
        assertThat(names("?id=0")).isEmpty();
    }

    @Test
    void 검색어와_번호_가운데_하나만_받는다() throws Exception {
        for (String query : List.of("", "?keyword=%20", "?keyword=a&id=1", "?keyword=" + encoded("가".repeat(101)))) {
            expectInvalid(get(HOSTS + query), "keyword");
        }
        expectError(get(HOSTS + "?id=a"), 400, "BAD_REQUEST");
    }

    private Map<String, Object> formOf(String email) {
        return with(fullForm(), "imageIds", List.of(newImage(memberId(email), "PROGRAM")));
    }

    private List<String> names(String query) throws Exception {
        return expectOk(get(HOSTS + query)).get("items").valueStream()
                .map(host -> host.get("activityName").asString()).toList();
    }
}
