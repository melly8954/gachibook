package com.gachibook.terms;

import static com.gachibook.common.security.PrincipalType.OPERATOR;
import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

class AdminTermsApiTest extends TermsTestBase {

    private static final LocalDate EARLIEST = TODAY.plusDays(7);

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            GET    | /api/admin/terms?type=TERMS_OF_SERVICE | {}
            GET    | /api/admin/terms/1                     | {}
            POST   | /api/admin/terms                       | {"type":"PRIVACY_POLICY","body":"본문","effectiveDate":"2027-04-01"}
            PUT    | /api/admin/terms/1                     | {"body":"본문","effectiveDate":"2027-04-01","version":0}
            DELETE | /api/admin/terms/1?version=0           | {}
            """)
    void 운영_담당과_방문자는_쓸_수_없다(String method, String path, String body) throws Exception {
        expectError(sendJson(method, path, bearer(OPERATOR, OPERATIONS), body), 403, "FORBIDDEN");
        expectError(sendJson(method, path, request -> request, body), 401, "UNAUTHENTICATED");
    }

    @ParameterizedTest
    @ValueSource(longs = {CONTENT, SUPER_ADMIN})
    void 콘텐츠_담당과_최고_관리자는_쓸_수_있다(long operator) throws Exception {
        expectOk(get(ADMIN + "?type=" + SERVICE, bearer(OPERATOR, operator)));
        expectCreated(sendJson("POST", ADMIN, bearer(OPERATOR, operator),
                "{\"type\":\"PRIVACY_POLICY\",\"body\":\"본문\",\"effectiveDate\":\"2027-04-01\"}"));
    }

    @Test
    void 등록하면_다음_번호의_시행_예정_버전이_된다() throws Exception {
        JsonNode created = expectCreated(create(SERVICE, "# 제1조\n\n본문", EARLIEST));

        assertThat(created.propertyNames()).containsExactlyInAnyOrder(
                "id", "type", "versionNo", "status", "effectiveDate", "body", "version");
        assertThat(created.get("type").asString()).isEqualTo(SERVICE);
        assertThat(created.get("versionNo").asInt()).isEqualTo(2);
        assertThat(created.get("status").asString()).isEqualTo("UPCOMING");
        assertThat(created.get("effectiveDate").asString()).isEqualTo("2027-03-17");
        assertThat(created.get("body").asString()).isEqualTo("# 제1조\n\n본문");
        assertThat(detail(created.get("id").asLong())).isEqualTo(created);
        // 다른 종류의 번호에는 영향이 없음
        assertThat(expectCreated(create(POLICY, "본문", EARLIEST)).get("versionNo").asInt()).isEqualTo(2);
    }

    // 003 SC-002
    @Test
    void 시행일은_게시하거나_고친_날로부터_7일_뒤부터다() throws Exception {
        expectFieldError(create(SERVICE, "본문", EARLIEST.minusDays(1)), "effectiveDate");
        assertThat(count(SERVICE)).isEqualTo(1);
        long id = expectCreated(create(SERVICE, "본문", EARLIEST)).get("id").asLong();

        clock.setTo(TODAY.plusDays(1).atStartOfDay());
        expectFieldError(update(id, "본문", EARLIEST, 0), "effectiveDate");
        assertThat(expectOk(update(id, "고친 본문", EARLIEST.plusDays(1), 0)).get("effectiveDate").asString())
                .isEqualTo("2027-03-18");
    }

    @Test
    void 본문은_비울_수_없고_50000자까지다() throws Exception {
        expectFieldError(create(SERVICE, " \n ", EARLIEST), "body");
        expectFieldError(create(SERVICE, "가".repeat(50_001), EARLIEST), "body");
        long id = expectCreated(create(SERVICE, "가".repeat(50_000), EARLIEST)).get("id").asLong();
        expectFieldError(update(id, "", EARLIEST, 0), "body");
        expectFieldError(update(id, "가".repeat(50_001), EARLIEST, 0), "body");
    }

    @Test
    void 시행된_버전은_고치거나_지울_수_없다() throws Exception {
        long current = insert(SERVICE, 2, TODAY);

        for (long id : new long[] {serviceV1, current}) {
            expectError(update(id, "본문", EARLIEST, 0), 422, "TERMS_ALREADY_EFFECTIVE");
            expectError(delete(id, 0), 422, "TERMS_ALREADY_EFFECTIVE");
        }
        assertThat(detail(current).get("body").asString()).isEqualTo("TERMS_OF_SERVICE v2");
        assertThat(count(SERVICE)).isEqualTo(2);
    }

    @Test
    void 시행_예정이_있으면_새로_등록할_수_없고_그_버전을_알려_준다() throws Exception {
        long upcoming = insert(SERVICE, 2, TODAY.plusDays(1));

        JsonNode error = expectError(create(SERVICE, "본문", EARLIEST), 422, "TERMS_UPCOMING_EXISTS");
        assertThat(error.get("details").get("upcomingId").asLong()).isEqualTo(upcoming);
        assertThat(count(SERVICE)).isEqualTo(2);
    }

    @Test
    void 시행_예정을_고치면_새_버전을_돌려준다() throws Exception {
        long id = insert(SERVICE, 2, TODAY.plusDays(1));

        JsonNode updated = expectOk(update(id, "고친 본문", EARLIEST, 0));
        assertThat(updated.get("body").asString()).isEqualTo("고친 본문");
        assertThat(updated.get("versionNo").asInt()).isEqualTo(2);
        assertThat(updated.get("version").asLong()).isEqualTo(1);

        expectError(update(id, "나중", EARLIEST, 0), 409, "CONFLICT_MODIFIED");
        expectError(delete(id, 0), 409, "CONFLICT_MODIFIED");
        assertThat(detail(id).get("body").asString()).isEqualTo("고친 본문");
    }

    @Test
    void 지운_시행_예정_버전의_번호는_다시_쓴다() throws Exception {
        long id = insert(SERVICE, 2, EARLIEST);

        assertThat(expectOk(delete(id, 0)).isNull()).isTrue();
        assertThat(expectCreated(create(SERVICE, "본문", EARLIEST)).get("versionNo").asInt()).isEqualTo(2);
    }

    @Test
    void 목록은_최신_버전부터_본문_없이_보인다() throws Exception {
        for (int no = 2; no <= 12; no++) {
            insert(SERVICE, no, LocalDate.of(2027, 1, no));
        }

        JsonNode first = expectOk(get(ADMIN + "?type=" + SERVICE, bearer(OPERATOR, CONTENT)));
        assertThat(first.get("totalElements").asInt()).isEqualTo(12);
        assertThat(first.get("items")).hasSize(10);
        assertThat(first.get("items").get(0).get("versionNo").asInt()).isEqualTo(12);
        assertThat(first.get("items").get(0).propertyNames()).containsExactlyInAnyOrder(
                "id", "type", "versionNo", "status", "effectiveDate", "version");

        JsonNode oldest = expectOk(get(ADMIN + "?type=" + SERVICE + "&sort=versionNo,asc", bearer(OPERATOR, CONTENT)));
        assertThat(oldest.get("items").get(0).get("versionNo").asInt()).isEqualTo(1);
    }

    @Test
    void 잘못된_요청은_400이고_없는_버전은_404다() throws Exception {
        expectFieldError(get(ADMIN + "?type=" + SERVICE + "&sort=effectiveDate,desc", bearer(OPERATOR, CONTENT)), "sort");
        expectError(get(ADMIN, bearer(OPERATOR, CONTENT)), 400, "BAD_REQUEST");
        expectError(get(ADMIN + "?type=NOTICE", bearer(OPERATOR, CONTENT)), 400, "BAD_REQUEST");
        expectError(sendJson("POST", ADMIN, bearer(OPERATOR, CONTENT), "{}"), 400, "VALIDATION_FAILED");
        expectError(get(ADMIN + "/999", bearer(OPERATOR, CONTENT)), 404, "NOT_FOUND");
        expectError(update(999, "본문", EARLIEST, 0), 404, "NOT_FOUND");
        expectError(delete(999, 0), 404, "NOT_FOUND");
    }

    private void expectFieldError(HttpResponse<String> response, String field) {
        JsonNode errors = expectError(response, 400, "VALIDATION_FAILED").get("fieldErrors");
        assertThat(errors).hasSize(1);
        assertThat(errors.get(0).get("field").asString()).isEqualTo(field);
    }
}
