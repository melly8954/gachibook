package com.gachibook.pricerange;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;

class PublicPriceRangeApiTest extends PriceRangeTestBase {

    @Test
    void 로그인_없이_보이고_저장해_두지_않는다() throws Exception {
        HttpResponse<String> response = get("/api/price-ranges");

        var data = expectOk(response);
        assertThat(ranges(data)).containsExactly("0~1", "1~30000", "30000~50000", "50000~100000", "100000~");
        assertThat(data.propertyNames()).containsExactly("items");
        assertThat(data.get("items").get(0).propertyNames())
                .containsExactlyInAnyOrder("id", "lowerBound", "upperBound");
        // 003 SC-001: 다음 조회 때 바로 반영
        assertThat(response.headers().firstValue("Cache-Control").orElse("")).contains("no-store");
    }

    @Test
    void 바꾼_순서와_구간이_바로_보인다() throws Exception {
        expectOk(reorder(5, 1, 2, 3, 4));
        // 순서만 바뀌어도 버전이 올라간다
        expectOk(delete(1, 1));

        assertThat(ranges(expectOk(get("/api/price-ranges"))))
                .containsExactly("100000~", "1~30000", "30000~50000", "50000~100000");
    }
}
