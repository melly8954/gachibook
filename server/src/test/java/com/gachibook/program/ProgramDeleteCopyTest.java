package com.gachibook.program;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.support.ConcurrentRequests;
import com.gachibook.support.ConcurrentRequests.Sql;
import com.gachibook.support.ProgramApiTestBase;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 프로그램의 삭제와 복제 (006 FR-010, FR-011, 시나리오 6·7) */
class ProgramDeleteCopyTest extends ProgramApiTestBase {

    @Test
    void 작성_중_프로그램은_완전히_지운다() throws Exception {
        App host = host();
        long id = created(host, fullForm());

        expectError(delete(host, id, 99), 409, "CONFLICT_MODIFIED");
        expectNull(delete(host, id));

        assertThat(count("program")).isZero();
        assertThat(count("program_image")).isZero();
        expectError(host.get(PROGRAMS + "/" + id), 404, "NOT_FOUND");
    }

    @Test
    void 일정이_있는_작성_중_프로그램은_지울_수_없다() throws Exception {
        App host = host();
        long id = created(host, fullForm());
        cancelSchedule(newSchedule(id, Duration.ofDays(1)));

        // 상태를 버전보다 먼저 확인
        expectBlocked(delete(host, id, 99), "DRAFT_HAS_SCHEDULE");
        assertThat(count("program")).isEqualTo(1);
    }

    @Test
    void 공개_중이면_지울_수_없고_비공개는_삭제_표시한다() throws Exception {
        App host = host();
        long id = published(host, fullForm());
        newSchedule(id, Duration.ofDays(1));

        expectBlocked(delete(host, id), "PUBLIC");
        expectOk(unpublish(host, id));
        expectError(delete(host, id, 0), 409, "CONFLICT_MODIFIED");
        expectNull(delete(host, id));

        assertThat(programValue(id, "deleted_at", java.sql.Timestamp.class).toInstant()).isEqualTo(time.instant());
        assertThat(count("program_schedule")).isEqualTo(1);
        expectGone(host, id);
    }

    @Test
    void 운영자가_비공개한_프로그램도_삭제_표시한다() throws Exception {
        App host = host();
        long id = published(host, fullForm());
        hideByOperator(id, "사유");

        expectNull(delete(host, id));
        expectGone(host, id);
    }

    @Test
    void 복제본은_같은_내용의_작성_중_프로그램이다() throws Exception {
        App host = host();
        Map<String, Object> form = with(fullForm(), "imageIds", List.of(newImage(), newImage()));
        long id = published(host, form);
        newSchedule(id, Duration.ofDays(1));
        hideCategory((long) form.get("categoryId"));
        JsonNode source = detail(host, id);

        JsonNode copy = expectCreated(copy(host, id));

        long copyId = copy.get("id").asLong();
        assertThat(copyId).isNotEqualTo(id);
        assertThat(copy.get("status").asString()).isEqualTo("DRAFT");
        assertThat(copy.get("operatorHiddenReason").isNull()).isTrue();
        assertThat(copy.get("hasSchedule").asBoolean()).isFalse();
        assertThat(copy.get("version").asLong()).isZero();
        assertThat(copy.get("category").get("hidden").asBoolean()).isTrue();
        for (String field : List.of("title", "intro", "category", "roadAddress", "detailAddress", "zipCode", "sido",
                "sigungu", "images", "price", "type", "level", "durationMinutes", "inclusions", "materials",
                "confirmMode", "maxPartySize", "bookingCloseHours")) {
            assertThat(copy.get(field)).as(field).isEqualTo(source.get(field));
        }
        assertThat(programValue(copyId, "first_published_at", java.sql.Timestamp.class)).isNull();
        assertThat(programValue(copyId, "region_code", String.class)).isEqualTo("41135");

        // 원본의 사진을 빼도 복제본에 남음
        expectOk(update(host, id, with(form, "imageIds", List.of(newImage()))));
        assertThat(detail(host, copyId).get("images")).isEqualTo(source.get("images"));
    }

    // 006 FR-011, 011 research R3: 복제로 비공개를 피하지 못하게 함
    @Test
    void 운영자가_비공개한_동안에는_복제할_수_없다() throws Exception {
        App host = host();
        Staff staff = staff(Role.OPERATIONS);
        long id = published(host, fullForm());
        expectNull(hide(staff, id, "신고된 내용"));

        JsonNode error = expectError(copy(host, id), 422, "PROGRAM_OPERATOR_HIDDEN");
        assertThat(error.get("message").asString()).isEqualTo("운영자가 비공개한 프로그램이라 복제할 수 없어요.");
        assertThat(error.at("/details/reason").asString()).isEqualTo("신고된 내용");
        assertThat(count("program")).isEqualTo(1);

        expectNull(releaseHiding(staff, id));
        expectCreated(copy(host, id));
    }

    @Test
    void 제목만_있는_프로그램도_복제한다() throws Exception {
        App host = host();
        long id = created(host, titleOnly());

        assertThat(expectCreated(copy(host, id)).get("category").isNull()).isTrue();
    }

    @Test
    void 복제를_기다리는_사이_카테고리가_바뀌면_거절한다() throws Exception {
        App host = host();
        long id = created(host, fullForm());
        Sql changed = Sql.of("update program set category_id = " + newCategory() + ", version = version + 1");

        expectError(ConcurrentRequests.duringUncommitted(dataSource, changed, () -> copy(host, id)),
                409, "CONFLICT_MODIFIED");
        assertThat(count("program")).isEqualTo(1);
    }

    private void expectBlocked(HttpResponse<String> response, String reason) {
        JsonNode reasons = expectError(response, 422, "PROGRAM_DELETE_BLOCKED").get("details").get("reasons");
        assertThat(reasons.valueStream().map(JsonNode::asString)).containsExactly(reason);
    }

    // 삭제 표시 뒤에는 호스트의 모든 API에서 없는 것과 같음
    private void expectGone(App host, long id) throws Exception {
        expectError(host.get(PROGRAMS + "/" + id), 404, "NOT_FOUND");
        expectError(update(host, id, titleOnly()), 404, "NOT_FOUND");
        expectError(publish(host, id), 404, "NOT_FOUND");
        expectError(unpublish(host, id), 404, "NOT_FOUND");
        expectError(copy(host, id), 404, "NOT_FOUND");
        expectError(delete(host, id), 404, "NOT_FOUND");
        assertThat(expectOk(host.get(PROGRAMS)).get("items").isEmpty()).isTrue();
    }
}
