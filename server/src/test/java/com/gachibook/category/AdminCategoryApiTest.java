package com.gachibook.category;

import static com.gachibook.common.security.PrincipalType.OPERATOR;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

class AdminCategoryApiTest extends CategoryTestBase {

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            GET    | /api/admin/categories             | {}
            POST   | /api/admin/categories             | {"name":"음악","icon":"MUSIC"}
            PUT    | /api/admin/categories/1           | {"name":"음악","icon":"MUSIC","hidden":false,"version":0}
            PUT    | /api/admin/categories/order       | {"items":[{"id":1,"version":0}]}
            DELETE | /api/admin/categories/1?version=0 | {}
            """)
    void 운영_담당과_방문자는_쓸_수_없다(String method, String path, String body) throws Exception {
        expectError(sendJson(method, path, bearer(OPERATOR, OPERATIONS), body), 403, "FORBIDDEN");
        expectError(sendJson(method, path, request -> request, body), 401, "UNAUTHENTICATED");
        assertThat(adminNames()).containsExactly("공예", "요리", "베이킹", "드로잉·미술");
    }

    @ParameterizedTest
    @ValueSource(longs = {CONTENT, SUPER_ADMIN})
    void 콘텐츠_담당과_최고_관리자는_관리할_수_있다(long operator) throws Exception {
        expectOk(get(ADMIN, bearer(OPERATOR, operator)));
        expectCreated(sendJson("POST", ADMIN, bearer(OPERATOR, operator), createBody("음악", "MUSIC")));
    }

    @Test
    void 추가하면_맨_뒤에_붙는다() throws Exception {
        JsonNode created = expectCreated(create("  음악 "));

        assertThat(created.get("id").asLong()).isPositive();
        assertThat(created.get("name").asString()).isEqualTo("음악");
        assertThat(created.get("icon").asString()).isEqualTo("MUSIC");
        assertThat(created.get("hidden").asBoolean()).isFalse();
        assertThat(created.get("version").asLong()).isZero();
        assertThat(adminNames()).containsExactly("공예", "요리", "베이킹", "드로잉·미술", "음악");
    }

    @Test
    void 수정하면_새_버전을_돌려준다() throws Exception {
        JsonNode updated = expectOk(update(1, "도예", true, 0));

        assertThat(updated.get("name").asString()).isEqualTo("도예");
        assertThat(updated.get("icon").asString()).isEqualTo("MUSIC");
        assertThat(updated.get("hidden").asBoolean()).isTrue();
        assertThat(updated.get("version").asLong()).isEqualTo(1);
        // 돌려준 버전으로 바로 이어서 고칠 수 있어야 함
        expectOk(update(1, "공예", false, 1));
    }

    @Test
    void 삭제하면_목록에서_사라진다() throws Exception {
        assertThat(expectOk(delete(2, 0)).isNull()).isTrue();

        assertThat(adminNames()).containsExactly("공예", "베이킹", "드로잉·미술");
    }

    @Test
    void 숨긴_카테고리를_포함해_이름이_겹칠_수_없다() throws Exception {
        expectOk(update(1, "Craft", true, 0));

        for (String name : List.of("Craft", " Craft ", "cRAFT", "요리")) {
            expectError(create(name), 422, "CATEGORY_NAME_DUPLICATED");
        }
        expectError(update(2, "craft", false, 0), 422, "CATEGORY_NAME_DUPLICATED");
        assertThat(adminNames()).containsExactly("Craft", "요리", "베이킹", "드로잉·미술");
    }

    @Test
    void 자기_이름은_그대로_두거나_대소문자만_바꿀_수_있다() throws Exception {
        expectOk(update(1, "Craft", false, 0));
        expectOk(update(1, "craft", false, 1));
    }

    @Test
    void 이름은_1자부터_20자까지다() throws Exception {
        for (String name : List.of("", "   ", "가".repeat(21))) {
            for (var response : List.of(create(name), update(1, name, false, 0))) {
                JsonNode errors = expectError(response, 400, "VALIDATION_FAILED").get("fieldErrors");
                assertThat(errors).hasSize(1);
                assertThat(errors.get(0).get("field").asString()).isEqualTo("name");
            }
        }
        expectCreated(create(" " + "가".repeat(20) + " "));
    }

    @Test
    void 목록에_없는_아이콘은_저장할_수_없다() throws Exception {
        expectError(sendJson("POST", ADMIN, bearer(OPERATOR, CONTENT), createBody("음악", "ROCKET")), 400, "BAD_REQUEST");
        expectError(sendJson("POST", ADMIN, bearer(OPERATOR, CONTENT), "{\"name\":\"음악\"}"), 400, "VALIDATION_FAILED");
    }

    @Test
    void 먼저_바뀐_카테고리는_수정하거나_삭제할_수_없다() throws Exception {
        expectOk(update(1, "도예", false, 0));

        expectError(update(1, "나중", false, 0), 409, "CONFLICT_MODIFIED");
        expectError(delete(1, 0), 409, "CONFLICT_MODIFIED");
        assertThat(adminNames()).contains("도예");
    }

    @Test
    void 없는_카테고리는_404다() throws Exception {
        expectError(update(999, "음악", false, 0), 404, "NOT_FOUND");
        expectError(delete(999, 0), 404, "NOT_FOUND");
    }
}
