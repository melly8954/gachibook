package com.gachibook.category;

import static com.gachibook.common.security.PrincipalType.OPERATOR;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CategoryOrderTest extends CategoryTestBase {

    @Test
    void 전체를_새_순서로_보내면_바뀐다() throws Exception {
        var data = expectOk(reorder(4, 1, 2, 3));

        assertThat(names(data)).containsExactly("드로잉·미술", "공예", "요리", "베이킹");
        assertThat(adminNames()).containsExactly("드로잉·미술", "공예", "요리", "베이킹");
        // 응답의 버전으로 바로 이어서 고칠 수 있어야 함
        expectOk(update(4, "미술", false, data.get("items").get(0).get("version").asLong()));
    }

    @Test
    void 추가된_카테고리를_모르고_보내면_거절한다() throws Exception {
        expectCreated(create("음악"));

        expectError(reorder(4, 3, 2, 1), 409, "CONFLICT_MODIFIED");
        assertThat(adminNames()).containsExactly("공예", "요리", "베이킹", "드로잉·미술", "음악");
    }

    @Test
    void 삭제된_카테고리를_모르고_보내면_거절한다() throws Exception {
        expectOk(delete(2, 0));

        expectError(reorder(4, 3, 2, 1), 409, "CONFLICT_MODIFIED");
        assertThat(adminNames()).containsExactly("공예", "베이킹", "드로잉·미술");
    }

    @Test
    void 수정된_카테고리를_모르고_보내면_거절한다() throws Exception {
        expectOk(update(2, "한식", false, 0));

        expectError(reorder(4, 3, 2, 1), 409, "CONFLICT_MODIFIED");
        assertThat(adminNames()).containsExactly("공예", "한식", "베이킹", "드로잉·미술");
    }

    @Test
    void 일부만_보내거나_같은_것을_두_번_보내면_거절한다() throws Exception {
        expectError(reorder(4, 3, 2), 409, "CONFLICT_MODIFIED");
        expectError(reorder(4, 3, 2, 2), 409, "CONFLICT_MODIFIED");
        expectError(reorder(1, 2, 3, 4, 4), 409, "CONFLICT_MODIFIED");
        expectError(reorder(), 409, "CONFLICT_MODIFIED");
        assertThat(adminNames()).containsExactly("공예", "요리", "베이킹", "드로잉·미술");
    }

    @Test
    void 빠진_값이_있으면_400이다() throws Exception {
        for (String body : new String[] {"{}", "{\"items\":[null]}", "{\"items\":[{\"id\":1}]}"}) {
            expectError(sendJson("PUT", ADMIN + "/order", bearer(OPERATOR, CONTENT), body), 400, "VALIDATION_FAILED");
        }
    }
}
