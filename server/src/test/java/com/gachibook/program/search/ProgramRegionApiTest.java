package com.gachibook.program.search;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 고를 수 있는 지역 (007 research R9, program-search-api 4장) */
class ProgramRegionApiTest extends ProgramSearchTestBase {

    @Test
    void 프로그램이_있는_지역만_코드_순으로_준다() throws Exception {
        App host = host();
        for (String address : new String[] {ADDRESS, SEJONG, "서울특별시 마포구 월드컵북로 400",
                "서울특별시 종로구 세종대로 175", "서울특별시 종로구 세종대로 175"}) {
            shown(host, with(fullForm(), "roadAddress", address), DAY);
        }

        JsonNode items = expectOk(get(REGIONS)).get("items");

        assertThat(items.toString()).isEqualTo("""
                [{"sido":"11","name":"서울특별시","regions":[{"regionCode":"11110","name":"종로구"},\
                {"regionCode":"11440","name":"마포구"}]},\
                {"sido":"36","name":"세종특별자치시","regions":[]},\
                {"sido":"41","name":"경기도","regions":[{"regionCode":"41135","name":"성남시 분당구"}]}]""");
    }

    @Test
    void 이름이_둘이면_가장_최근에_수정한_프로그램의_이름을_쓴다() throws Exception {
        App host = host();
        long renamed = shown(host, fullForm(), DAY);
        shown(host, fullForm(), DAY);
        jdbc.sql("""
                update program set sido = '경기특별자치도', sigungu = '분당시', updated_at = updated_at + interval '1 hour'
                 where id = ?""").param(renamed).update();

        JsonNode items = expectOk(get(REGIONS)).get("items");

        assertThat(items).hasSize(1);
        assertThat(items.get(0).get("name").asString()).isEqualTo("경기특별자치도");
        assertThat(items.get(0).get("regions")).hasSize(1);
        assertThat(items.at("/0/regions/0/name").asString()).isEqualTo("분당시");
    }
}
