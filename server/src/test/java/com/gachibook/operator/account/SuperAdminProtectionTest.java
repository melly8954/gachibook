package com.gachibook.operator.account;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.support.OperatorApiTestBase;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

class SuperAdminProtectionTest extends OperatorApiTestBase {

    private static final String OTHER = "other@gachibook.example";

    @Test
    void 자기_자신은_비활성화하거나_초기화하거나_역할을_바꿀_수_없다() throws Exception {
        Browser admin = superAdmin();
        String me = OPERATORS + "/" + idOf("root@gachibook.example");
        JsonNode before = expectOk(admin.get(me));
        assertThat(before.get("self").asBoolean()).isTrue();

        for (String action : List.of("deactivate", "password-reset", "otp-reset")) {
            expectError(admin.post(me + "/" + action, ""), 422, "OPERATOR_SELF_CHANGE_DENIED");
        }
        String body = "{\"name\":\"새이름\",\"roles\":[\"%s\"],\"version\":" + before.get("version") + "}";
        expectError(admin.put(me, body.formatted("OPERATIONS")), 422, "OPERATOR_SELF_CHANGE_DENIED");
        assertThat(expectOk(admin.get(me))).isEqualTo(before);

        // 이름은 자기 것도 바꿀 수 있음
        assertThat(expectOk(admin.put(me, body.formatted("SUPER_ADMIN"))).get("name").asString()).isEqualTo("새이름");
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void 두_명이_동시에_서로를_내려도_한_명은_남는다(boolean deactivate) throws Exception {
        Browser first = superAdmin();
        Browser second = enrolled(OTHER, Role.SUPER_ADMIN).browser();
        long firstId = idOf("root@gachibook.example");
        long secondId = idOf(OTHER);

        for (int i = 0; i < 10; i++) {
            // 같은 쿠키와 버전으로 되풀이할 수 있게 맞춤
            jdbc.sql("""
                    update operator_account set active = true, role_super_admin = true, role_content = false,
                        version = 0, session_epoch = (select max(session_epoch) from operator_session)""").update();
            List<Integer> statuses = together(() -> remove(first, secondId, deactivate),
                    () -> remove(second, firstId, deactivate));

            // 진 쪽은 로그인 확인 전이면 401, 후이면 403
            assertThat(statuses).filteredOn(status -> status == 200).hasSize(1);
            assertThat(statuses).filteredOn(status -> status != 200).allMatch(status -> status == 401 || status == 403);
            assertThat(jdbc.sql("select count(*) from operator_account where active and role_super_admin")
                    .query(Integer.class).single()).isEqualTo(1);
        }
    }

    private int remove(Browser by, long id, boolean deactivate) throws Exception {
        String path = OPERATORS + "/" + id;
        return (deactivate
                ? by.post(path + "/deactivate", "")
                : by.put(path, "{\"name\":\"이름\",\"roles\":[\"CONTENT\"],\"version\":0}")).statusCode();
    }

    private static List<Integer> together(Callable<Integer> one, Callable<Integer> two) throws Exception {
        try (var threads = Executors.newFixedThreadPool(2)) {
            var results = threads.invokeAll(List.of(one, two));
            return List.of(results.get(0).get(), results.get(1).get());
        }
    }
}
