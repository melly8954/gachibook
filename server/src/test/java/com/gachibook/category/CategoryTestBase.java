package com.gachibook.category;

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

/** 카테고리 테스트의 기반. 실제 HTTP로 저장해 롤백할 수 없으므로 테스트마다 처음 데이터로 되돌린다 */
abstract class CategoryTestBase extends ApiTestBase {

    static final String ADMIN = "/api/admin/categories";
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
        jdbc.execute("""
                truncate category, program, program_image, program_schedule, schedule_session, booking,
                         booking_history, banner, recommended_program, schedule_announcement
                restart identity""");
        jdbc.execute("""
                insert into category (name, icon, display_order, hidden, version, created_at, updated_at)
                values ('공예', 'AMPHORA', 1, false, 0, now(), now()),
                       ('요리', 'CHEF_HAT', 2, false, 0, now(), now()),
                       ('베이킹', 'CROISSANT', 3, false, 0, now(), now()),
                       ('드로잉·미술', 'PALETTE', 4, false, 0, now(), now())
                """);
    }

    HttpResponse<String> create(String name) throws Exception {
        return sendJson("POST", ADMIN, bearer(OPERATOR, CONTENT), createBody(name, "MUSIC"));
    }

    HttpResponse<String> update(long id, String name, boolean hidden, long version) throws Exception {
        return sendJson("PUT", ADMIN + "/" + id, bearer(OPERATOR, CONTENT), updateBody(name, hidden, version));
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

    List<String> adminNames() throws Exception {
        return names(expectOk(get(ADMIN, bearer(OPERATOR, CONTENT))));
    }

    List<String> publicNames() throws Exception {
        return names(expectOk(get("/api/categories")));
    }

    static List<String> names(JsonNode data) {
        return data.get("items").valueStream().map(item -> item.get("name").asString()).toList();
    }

    static String createBody(String name, String icon) {
        return "{\"name\":\"%s\",\"icon\":\"%s\"}".formatted(name, icon);
    }

    static String updateBody(String name, boolean hidden, long version) {
        return "{\"name\":\"%s\",\"icon\":\"MUSIC\",\"hidden\":%b,\"version\":%d}".formatted(name, hidden, version);
    }
}
