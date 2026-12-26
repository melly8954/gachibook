package com.gachibook.program;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.ProgramApiTestBase;
import java.sql.Timestamp;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 프로그램의 저장, 공개, 비공개 (006 FR-003, FR-005, research R1, R2) */
class ProgramApiTest extends ProgramApiTestBase {

    private static final String[] REQUIRED = {"intro", "categoryId", "roadAddress", "imageIds", "price", "type", "level",
            "durationMinutes", "confirmMode"};

    @Test
    void 제목만으로_등록하면_처음_값이_들어간다() throws Exception {
        App host = host();

        JsonNode program = expectCreated(create(host, with(titleOnly(), "title", "  물레 체험 ")));

        assertThat(program.get("title").asString()).isEqualTo("물레 체험");
        assertThat(program.get("status").asString()).isEqualTo("DRAFT");
        assertThat(program.get("maxPartySize").asInt()).isEqualTo(4);
        assertThat(program.get("bookingCloseHours").asInt()).isEqualTo(3);
        assertThat(program.get("images").isEmpty()).isTrue();
        assertThat(program.get("hasSchedule").asBoolean()).isFalse();
        assertThat(program.get("version").asLong()).isZero();
        for (String empty : List.of("intro", "category", "roadAddress", "detailAddress", "zipCode", "sido", "sigungu",
                "price", "type", "level", "durationMinutes", "inclusions", "materials", "confirmMode",
                "guestVisibility", "operatorHiddenReason")) {
            assertThat(program.get(empty).isNull()).as(empty).isTrue();
        }
        assertThat(detail(host, program.get("id").asLong())).isEqualTo(program);
    }

    @Test
    void 저장한_내용을_그대로_돌려준다() throws Exception {
        App host = host();
        Map<String, Object> form = fullForm();

        JsonNode program = expectCreated(create(host, form));

        for (String field : List.of("title", "intro", "roadAddress", "detailAddress", "price", "type", "level",
                "durationMinutes", "inclusions", "materials", "confirmMode", "maxPartySize", "bookingCloseHours")) {
            assertThat(program.get(field).asString()).as(field).isEqualTo(form.get(field).toString());
        }
        assertThat(program.get("category").get("id").asLong()).isEqualTo(form.get("categoryId"));
        assertThat(program.get("category").get("hidden").asBoolean()).isFalse();
        JsonNode image = program.get("images").get(0);
        assertThat(List.of(image.get("imageId").asLong())).isEqualTo(form.get("imageIds"));
        assertThat(image.get("url").asString()).startsWith("http");
        assertThat(image.get("width").asInt()).isEqualTo(40);
        assertThat(image.get("height").asInt()).isEqualTo(20);
    }

    @Test
    void 저장은_전체를_바꾸고_옛_버전은_거절한다() throws Exception {
        App host = host();
        long id = created(host, fullForm());

        JsonNode saved = expectOk(update(host, id, titleOnly(), 0));

        assertThat(saved.get("version").asLong()).isEqualTo(1);
        assertThat(saved.get("price").isNull()).isTrue();
        assertThat(saved.get("roadAddress").isNull()).isTrue();
        assertThat(saved.get("zipCode").isNull()).isTrue();
        assertThat(saved.get("images").isEmpty()).isTrue();
        // 처음 값은 만들 때만 들어감
        assertThat(saved.get("maxPartySize").isNull()).isTrue();
        expectError(update(host, id, titleOnly(), 0), 409, "CONFLICT_MODIFIED");
        expectInvalid(host.put(PROGRAMS + "/" + id, body(titleOnly())), "version");
    }

    @Test
    void 빠진_항목을_모두_알리고_채우면_공개된다() throws Exception {
        App host = host();
        long id = created(host, titleOnly());

        expectInvalid(publish(host, id), REQUIRED);
        assertThat(programValue(id, "status", String.class)).isEqualTo("DRAFT");

        Map<String, Object> form = fullForm();
        expectOk(update(host, id, with(form, "imageIds", List.of())));
        expectInvalid(publish(host, id), "imageIds");

        form.put("inclusions", null);
        form.put("materials", null);
        form.put("detailAddress", null);
        expectOk(update(host, id, form));
        JsonNode published = expectOk(publish(host, id));
        assertThat(published.get("status").asString()).isEqualTo("PUBLIC");
        assertThat(published.get("version").asLong()).isEqualTo(programVersion(id));
    }

    @Test
    void 최대_인원과_예약_마감도_비우면_공개할_수_없다() throws Exception {
        App host = host();
        long id = created(host, fullForm());
        Map<String, Object> form = with(fullForm(), "maxPartySize", null);
        form.put("bookingCloseHours", null);
        expectOk(update(host, id, form));

        expectInvalid(publish(host, id), "maxPartySize", "bookingCloseHours");
    }

    @Test
    void 화면에서_본_버전과_다르면_공개하지_않는다() throws Exception {
        App host = host();
        long id = created(host, fullForm());
        expectOk(update(host, id, fullForm()));

        expectError(publish(host, id, 0), 409, "CONFLICT_MODIFIED");
        expectInvalid(host.post(PROGRAMS + "/" + id + "/publication", "{}"), "version");
    }

    @Test
    void 한_번_공개한_프로그램은_필수_항목을_비울_수_없다() throws Exception {
        App host = host();
        Map<String, Object> form = fullForm();
        long id = published(host, form);

        for (int i = 0; i < 2; i++) {
            expectInvalid(update(host, id, with(form, "intro", " ")), "intro");
            expectInvalid(update(host, id, with(form, "imageIds", List.of())), "imageIds");
            expectInvalid(update(host, id, titleOnly()), "intro", "categoryId", "roadAddress", "imageIds", "price",
                    "type", "level", "durationMinutes", "confirmMode", "maxPartySize", "bookingCloseHours");
            // 두 번째는 비공개에서 확인
            if (i == 0) {
                expectOk(unpublish(host, id));
            }
        }
        assertThat(detail(host, id).get("intro").asString()).isEqualTo(form.get("intro"));
    }

    @Test
    void 공개한_뒤에도_확정_방식을_바꿀_수_있다() throws Exception {
        App host = host();
        Map<String, Object> form = fullForm();
        long id = published(host, form);

        JsonNode saved = expectOk(update(host, id, with(form, "confirmMode", "AUTO")));

        assertThat(saved.get("confirmMode").asString()).isEqualTo("AUTO");
        assertThat(saved.get("status").asString()).isEqualTo("PUBLIC");
    }

    @Test
    void 다시_공개해도_처음_공개한_시각은_그대로다() throws Exception {
        App host = host();
        long id = published(host, fullForm());
        Timestamp first = programValue(id, "first_published_at", Timestamp.class);
        assertThat(first.toInstant()).isEqualTo(time.instant());

        time.advance(Duration.ofMinutes(5));
        assertThat(expectOk(unpublish(host, id)).get("status").asString()).isEqualTo("PRIVATE");
        assertThat(programValue(id, "first_published_at", Timestamp.class)).isEqualTo(first);
        expectOk(publish(host, id));
        assertThat(programValue(id, "first_published_at", Timestamp.class)).isEqualTo(first);
    }

    @Test
    void 비공개로_바꿔도_예정된_일정은_그대로다() throws Exception {
        App host = host();
        long id = published(host, fullForm());
        newSchedule(id, Duration.ofDays(1), Duration.ofDays(2));

        assertThat(expectOk(unpublish(host, id)).get("hasSchedule").asBoolean()).isTrue();
        assertThat(expectOk(publish(host, id)).get("guestVisibility").asString()).isEqualTo("VISIBLE");
    }

    @Test
    void 이미_처리한_것은_지금_상태를_알린다() throws Exception {
        App host = host();
        long id = created(host, fullForm());

        expectProcessed(unpublish(host, id), "DRAFT");
        expectOk(publish(host, id));
        // 상태를 버전보다 먼저 확인
        expectProcessed(publish(host, id, 0), "PUBLIC");
        expectOk(unpublish(host, id));
        expectProcessed(unpublish(host, id), "PRIVATE");
    }

    @Test
    void 운영자가_비공개한_프로그램은_공개할_수_없다() throws Exception {
        App host = host();
        long id = published(host, fullForm());
        hideByOperator(id, "사진이 규정에 맞지 않음");

        JsonNode program = detail(host, id);
        assertThat(program.get("status").asString()).isEqualTo("OPERATOR_HIDDEN");
        assertThat(program.get("operatorHiddenReason").asString()).isEqualTo("사진이 규정에 맞지 않음");
        JsonNode error = expectError(publish(host, id), 422, "PROGRAM_OPERATOR_HIDDEN");
        assertThat(error.get("details").get("reason").asString()).isEqualTo("사진이 규정에 맞지 않음");
        expectProcessed(unpublish(host, id), "OPERATOR_HIDDEN");
        expectOk(update(host, id, fullForm()));
    }

    @Test
    void 공개한_프로그램이_손님에게_보이는지_알린다() throws Exception {
        App host = host();
        Map<String, Object> form = fullForm();
        long id = published(host, form);
        assertThat(detail(host, id).get("guestVisibility").asString()).isEqualTo("NO_UPCOMING_SCHEDULE");

        newSchedule(id, Duration.ofDays(1), Duration.ofDays(2));
        assertThat(detail(host, id).get("guestVisibility").asString()).isEqualTo("VISIBLE");
        assertThat(detail(host, id).get("hasSchedule").asBoolean()).isTrue();

        hideCategory((long) form.get("categoryId"));
        assertThat(detail(host, id).get("guestVisibility").asString()).isEqualTo("CATEGORY_HIDDEN");
        // 둘 다 해당하면 카테고리 숨김이 먼저
        time.advance(Duration.ofDays(3));
        expectOk(login(host, EMAIL, PASSWORD));
        assertThat(detail(host, id).get("guestVisibility").asString()).isEqualTo("CATEGORY_HIDDEN");

        assertThat(expectOk(unpublish(host, id)).get("guestVisibility").isNull()).isTrue();
    }

    private void expectProcessed(java.net.http.HttpResponse<String> response, String status) {
        assertThat(expectError(response, 409, "ALREADY_PROCESSED").get("details").get("currentStatus").asString())
                .isEqualTo(status);
    }
}
