package com.gachibook.program.search;

import com.gachibook.support.ProgramApiTestBase;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/** 손님의 프로그램 탐색 테스트의 기반. 지금은 2027-01-05(화) 12:00 KST이고 모두 로그인 없이 부른다 */
abstract class ProgramSearchTestBase extends ProgramApiTestBase {

    static final String SEARCH = "/api/programs";
    static final String REGIONS = "/api/program-regions";
    static final Duration HOUR = Duration.ofHours(1);
    static final Duration DAY = Duration.ofDays(1);

    /** 공개하고 시작 시각마다 단회 일정을 하나씩 더한 프로그램. 예약 마감은 fullForm대로 24시간 전 */
    long shown(App host, Map<String, Object> form, Duration... starts) throws Exception {
        long id = published(host, form);
        for (Duration start : starts) {
            newSchedule(id, start);
        }
        return id;
    }

    long titled(App host, String title) throws Exception {
        return shown(host, with(fullForm(), "title", title), DAY.multipliedBy(2));
    }

    JsonNode search(String query) throws Exception {
        return expectOk(get(SEARCH + query));
    }

    List<Long> ids(String query) throws Exception {
        return idsOf(search(query));
    }

    static List<Long> idsOf(JsonNode page) {
        return page.get("items").valueStream().map(item -> item.get("id").asLong()).toList();
    }

    static List<String> texts(JsonNode array) {
        return array.valueStream().map(JsonNode::asString).toList();
    }

    static String encoded(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
