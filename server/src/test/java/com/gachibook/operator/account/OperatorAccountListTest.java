package com.gachibook.operator.account;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.support.OperatorApiTestBase;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;

class OperatorAccountListTest extends OperatorApiTestBase {

    private Browser admin;

    @BeforeEach
    void data() throws Exception {
        // 이 계정의 이름은 "김운영"
        admin = superAdmin();
        save("하늘", "sky@gachibook.example", Role.CONTENT);
        save("가람", "River_1@gachibook.example", Role.OPERATIONS);
        save("김운영", "kim2@gachibook.example", Role.OPERATIONS, Role.CONTENT);
        save("나무", "tree@gachibook.example", Role.CONTENT);
        jdbc.sql("update operator_account set active = false where name = '나무'").update();
    }

    @Test
    void 이름_가나다순이고_이름이_같으면_만든_순서다() throws Exception {
        JsonNode list = list("");

        assertThat(emails(list)).containsExactly("river_1@gachibook.example", "root@gachibook.example",
                "kim2@gachibook.example", "tree@gachibook.example", "sky@gachibook.example");
        assertThat(list.get("totalElements").asInt()).isEqualTo(5);
        assertThat(list.get("page").asInt()).isEqualTo(1);
        assertThat(emails(list("?sort=name,asc"))).isEqualTo(emails(list));
        JsonNode root = list.get("items").get(1);
        assertThat(root.propertyNames()).containsExactlyInAnyOrder("id", "name", "email", "roles", "active",
                "otpEnrolled", "lastLoginAt", "createdAt");
        assertThat(root.get("otpEnrolled").asBoolean()).isTrue();
        assertThat(root.get("lastLoginAt").asString()).isEqualTo("2026-12-24T12:00:00+09:00");
        assertThat(list.get("items").get(0).get("lastLoginAt").isNull()).isTrue();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "role=CONTENT                  | kim2 tree sky",
            "role=OPERATIONS               | river_1 kim2",
            "role=SUPER_ADMIN              | root",
            "active=false                  | tree",
            "active=true&role=CONTENT      | kim2 sky",
            "keyword=김                    | root kim2",
            "keyword=RIVER                 | river_1",
            "keyword=%20하늘%20            | sky",
            "keyword=                      | river_1 root kim2 tree sky",
            "keyword=r_1                   | river_1",
            "keyword=k_m                   | ''",
            "keyword=%25                   | ''",
            "role=OPERATIONS&keyword=kim   | kim2"})
    void 조건에_맞는_계정만_보인다(String query, String expected) throws Exception {
        assertThat(emails(list("?" + encode(query)))).extracting(email -> email.split("@")[0])
                .containsExactlyElementsOf(expected.isEmpty() ? List.of() : List.of(expected.split(" ")));
    }

    @Test
    void 쪽을_나눠_보인다() throws Exception {
        for (int i = 10; i < 20; i++) {
            save("다" + i, "p" + i + "@gachibook.example", Role.CONTENT);
        }
        JsonNode second = list("?page=2");

        assertThat(second.get("items").size()).isEqualTo(5);
        assertThat(second.get("totalElements").asInt()).isEqualTo(15);
        assertThat(second.get("totalPages").asInt()).isEqualTo(2);
        assertThat(emails(second)).last().isEqualTo("sky@gachibook.example");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"sort=name,desc|sort", "sort=email,asc|sort", "sort=createdAt,desc|sort",
            "size=30|size", "page=0|page", "role=HOST|role"})
    void 쓸_수_없는_조건은_거절한다(String query, String field) throws Exception {
        assertThat(expectError(admin.get(OPERATORS + "?" + query), 400, "VALIDATION_FAILED")
                .at("/fieldErrors/0/field").asString()).isEqualTo(field);
    }

    @Test
    void 모르는_역할_값은_거절한다() throws Exception {
        expectError(admin.get(OPERATORS + "?role=BOSS"), 400, "BAD_REQUEST");
    }

    private JsonNode list(String query) throws Exception {
        return expectOk(admin.get(OPERATORS + query));
    }

    private static List<String> emails(JsonNode list) {
        return list.get("items").valueStream().map(item -> item.get("email").asString()).toList();
    }

    private void save(String name, String email, Role... roles) {
        accounts.save(new OperatorAccount(name, email, Set.of(roles), "hash", time.instant()));
    }

    // 한글만 인코딩하고 나머지는 적은 그대로 보냄
    private static String encode(String query) {
        StringBuilder encoded = new StringBuilder();
        query.chars().forEach(c -> encoded.append(c < 128 ? String.valueOf((char) c)
                : URLEncoder.encode(String.valueOf((char) c), StandardCharsets.UTF_8)));
        return encoded.toString();
    }
}
