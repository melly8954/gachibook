package com.gachibook.category;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;

class PublicCategoryApiTest extends CategoryTestBase {

    @Test
    void 로그인_없이_보이고_저장해_두지_않는다() throws Exception {
        HttpResponse<String> response = get("/api/categories");

        var first = expectOk(response).get("items").get(0);
        assertThat(first.propertyNames()).containsExactlyInAnyOrder("id", "name", "icon");
        assertThat(first.get("icon").asString()).isEqualTo("AMPHORA");
        // 003 SC-001: 다음 조회 때 바로 반영
        assertThat(response.headers().firstValue("Cache-Control").orElse("")).contains("no-store");
    }

    @Test
    void 바꾼_순서와_숨김이_바로_보인다() throws Exception {
        expectOk(update(2, "요리", true, 0));
        assertThat(publicNames()).containsExactly("공예", "베이킹", "드로잉·미술");

        expectOk(update(2, "요리", false, 1));
        expectOk(delete(1, 0));
        expectCreated(create("음악"));
        assertThat(publicNames()).containsExactly("요리", "베이킹", "드로잉·미술", "음악");
    }

    @Test
    void 바꾼_순서대로_보인다() throws Exception {
        expectOk(reorder(3, 4, 1, 2));

        assertThat(publicNames()).containsExactly("베이킹", "드로잉·미술", "공예", "요리");
    }
}
