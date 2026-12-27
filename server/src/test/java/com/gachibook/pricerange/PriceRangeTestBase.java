package com.gachibook.pricerange;

import static com.gachibook.common.security.PrincipalType.OPERATOR;

import com.gachibook.common.security.Role;
import com.gachibook.support.ApiTestBase;
import com.gachibook.support.OperatorRows;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;

/** 가격 구간 테스트의 기반. 실제 HTTP로 저장해 롤백할 수 없으므로 테스트마다 처음 데이터로 되돌린다 */
abstract class PriceRangeTestBase extends ApiTestBase {

    static final String ADMIN = "/api/admin/price-ranges";
    static final long CONTENT = 1;
    static final long OPERATIONS = 2;
    static final long SUPER_ADMIN = 3;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void data() {
        operators.put(CONTENT, Role.CONTENT);
        operators.put(OPERATIONS, Role.OPERATIONS);
        operators.put(SUPER_ADMIN, Role.SUPER_ADMIN);
        OperatorRows.create(jdbc, CONTENT, OPERATIONS, SUPER_ADMIN);
        jdbc.execute("truncate price_range restart identity");
        jdbc.execute("""
                insert into price_range (lower_bound, upper_bound, display_order, version, created_at, updated_at)
                values (0, 1, 1, 0, now(), now()),
                       (1, 30000, 2, 0, now(), now()),
                       (30000, 50000, 3, 0, now(), now()),
                       (50000, 100000, 4, 0, now(), now()),
                       (100000, null, 5, 0, now(), now())
                """);
    }

    HttpResponse<String> create(Integer lower, Integer upper) throws Exception {
        return sendJson("POST", ADMIN, bearer(OPERATOR, CONTENT), body(lower, upper, null));
    }

    HttpResponse<String> update(long id, Integer lower, Integer upper, long version) throws Exception {
        return sendJson("PUT", ADMIN + "/" + id, bearer(OPERATOR, CONTENT), body(lower, upper, version));
    }

    HttpResponse<String> delete(long id, long version) throws Exception {
        return send("DELETE", ADMIN + "/" + id + "?version=" + version, bearer(OPERATOR, CONTENT));
    }

    /** ids 순서로 바꾸기. 모두 처음 버전(0)으로 보낸다 */
    HttpResponse<String> reorder(int... ids) throws Exception {
        String items = IntStream.of(ids).mapToObj("{\"id\":%d,\"version\":0}"::formatted)
                .collect(Collectors.joining(","));
        return sendJson("PUT", ADMIN + "/order", bearer(OPERATOR, CONTENT), "{\"items\":[" + items + "]}");
    }

    List<String> ranges() throws Exception {
        return ranges(expectOk(get(ADMIN, bearer(OPERATOR, CONTENT))));
    }

    static List<String> ranges(JsonNode data) {
        return texts(data.get("items"), "lowerBound", "upperBound");
    }

    static List<String> gaps(JsonNode data) {
        return texts(data.get("gaps"), "from", "to");
    }

    // 끝이 없으면 "100000~"
    private static List<String> texts(JsonNode items, String from, String to) {
        return items.valueStream()
                .map(item -> item.get(from).asInt() + "~" + (item.get(to).isNull() ? "" : item.get(to).asInt()))
                .toList();
    }

    private static String body(Integer lower, Integer upper, Long version) {
        return "{\"lowerBound\":%d,\"upperBound\":%d,\"version\":%d}".formatted(lower, upper, version);
    }
}
