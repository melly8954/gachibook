package com.gachibook.operator;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.support.OperatorApiTestBase;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;

class OperatorAccessTest extends OperatorApiTestBase {

    // 002 data-model 4장의 표
    @ParameterizedTest
    @CsvSource({
            "SUPER_ADMIN,        BACKOFFICE CMS SYSTEM",
            "OPERATIONS,         BACKOFFICE",
            "CONTENT,            CMS",
            "OPERATIONS CONTENT, BACKOFFICE CMS"})
    void 역할마다_쓸_수_있는_메뉴와_API가_같다(String roles, String groups) throws Exception {
        List<String> allowed = List.of(groups.split(" "));
        Role[] given = Arrays.stream(roles.split(" ")).map(Role::valueOf).toArray(Role[]::new);
        Browser browser = enrolled("a@gachibook.example", given).browser();

        JsonNode me = expectOk(browser.me());
        assertThat(me.get("menuGroups").valueStream().map(JsonNode::asString)).containsExactlyElementsOf(allowed);
        assertThat(me.get("roles").valueStream().map(JsonNode::asString)).containsExactly(roles.split(" "));
        expectOk(browser.get("/api/admin/probe/any"));
        for (String group : List.of("BACKOFFICE", "CMS", "SYSTEM")) {
            var response = browser.get("/api/admin/probe/" + group.toLowerCase());
            if (allowed.contains(group)) {
                expectOk(response);
            } else {
                expectError(response, 403, "FORBIDDEN");
            }
        }
    }

    @Test
    void 내_계정을_보여_준다() throws Exception {
        JsonNode me = expectOk(enrolled("both@gachibook.example", Role.CONTENT, Role.OPERATIONS).browser().me());

        assertThat(me.propertyNames())
                .containsExactlyInAnyOrder("id", "name", "email", "roles", "otpEnrolled", "menuGroups");
        assertThat(me.get("name").asString()).isEqualTo("김운영");
        assertThat(me.get("email").asString()).isEqualTo("both@gachibook.example");
        assertThat(me.get("otpEnrolled").asBoolean()).isTrue();
    }
}
