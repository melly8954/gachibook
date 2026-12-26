package com.gachibook.program;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.ProgramApiTestBase;
import java.net.URLEncoder;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 장소의 확인과 주소 검색 (006 research R7) */
class ProgramAddressTest extends ProgramApiTestBase {

    private static final String UNKNOWN = "경기도 성남시 분당구 불정로 999";

    @Test
    void 우편번호와_지역은_서버가_정한다() throws Exception {
        App host = host();
        Map<String, Object> form = with(titleOnly(), "roadAddress", ADDRESS);
        form.put("zipCode", "00000");
        form.put("sido", "서울특별시");
        form.put("sigungu", "강남구");
        form.put("regionCode", "11680");

        JsonNode program = expectCreated(create(host, form));

        assertThat(program.get("zipCode").asString()).isEqualTo("13561");
        assertThat(program.get("sido").asString()).isEqualTo("경기도");
        assertThat(program.get("sigungu").asString()).isEqualTo("성남시 분당구");
        assertThat(programValue(program.get("id").asLong(), "region_code", String.class)).isEqualTo("41135");
    }

    @Test
    void 세종은_시군구가_비어_있고_공개할_수_있다() throws Exception {
        App host = host();
        long id = published(host, with(fullForm(), "roadAddress", SEJONG));

        JsonNode program = detail(host, id);
        assertThat(program.get("sido").asString()).isEqualTo("세종특별자치시");
        assertThat(program.get("sigungu").isNull()).isTrue();
    }

    @Test
    void 찾을_수_없는_주소는_저장하지_않는다() throws Exception {
        App host = host();
        long id = created(host, with(titleOnly(), "roadAddress", ADDRESS));

        expectInvalid(create(host, with(titleOnly(), "roadAddress", UNKNOWN)), "roadAddress");
        expectInvalid(update(host, id, with(titleOnly(), "roadAddress", UNKNOWN)), "roadAddress");
        assertThat(count("program")).isEqualTo(1);
        assertThat(detail(host, id).get("roadAddress").asString()).isEqualTo(ADDRESS);
    }

    @Test
    void 검색이_멈춰도_주소를_바꾸지_않은_저장은_된다() throws Exception {
        App host = host();
        Map<String, Object> form = with(titleOnly(), "roadAddress", ADDRESS);
        long id = created(host, form);
        addresses.setFailing(true);

        expectError(update(host, id, with(with(form, "title", "새 제목"), "roadAddress", SEJONG)), 503,
                "TEMPORARY_ERROR");
        expectError(create(host, form), 503, "TEMPORARY_ERROR");
        assertThat(count("program")).isEqualTo(1);
        JsonNode unchanged = detail(host, id);
        assertThat(unchanged.get("title").asString()).isEqualTo(form.get("title"));
        assertThat(unchanged.get("version").asLong()).isZero();

        JsonNode saved = expectOk(update(host, id, with(form, "title", "새 제목")));
        assertThat(saved.get("title").asString()).isEqualTo("새 제목");
        assertThat(saved.get("zipCode").asString()).isEqualTo("13561");
        expectOk(update(host, id, titleOnly()));
    }

    @Test
    void 다른_이유로_거절할_저장은_주소를_찾지_않는다() throws Exception {
        App host = host();
        long id = created(host, titleOnly());
        expectOk(update(host, id, titleOnly()));
        Map<String, Object> form = with(titleOnly(), "roadAddress", UNKNOWN);

        // 내용이 같으면 버전이 오르지 않으므로 다른 버전으로 확인
        expectError(update(host, id, form, 99), 409, "CONFLICT_MODIFIED");
        expectError(update(host, 0, form, 0), 404, "NOT_FOUND");
        expectError(update(approvedHost("b@example.com", "나무와손"), id, form, 0), 404, "NOT_FOUND");
        setHostStatus(EMAIL, "SUSPENDED");
        expectError(create(host, form), 422, "HOST_SUSPENDED");

        assertThat(addresses.calls()).isZero();
    }

    @Test
    void 주소를_검색한다() throws Exception {
        App host = host();

        JsonNode found = expectOk(search(host, " 분당구 불정로 ", null));

        assertThat(found.propertyNames())
                .containsExactlyInAnyOrder("items", "page", "size", "totalElements", "totalPages");
        assertThat(found.get("page").asInt()).isEqualTo(1);
        assertThat(found.get("size").asInt()).isEqualTo(10);
        assertThat(found.get("totalElements").asInt()).isEqualTo(1);
        assertThat(found.get("totalPages").asInt()).isEqualTo(1);
        JsonNode address = found.get("items").get(0);
        assertThat(address.propertyNames()).containsExactlyInAnyOrder("roadAddress", "jibunAddress", "zipCode");
        assertThat(address.get("roadAddress").asString()).isEqualTo(ADDRESS);

        JsonNode second = expectOk(search(host, "분당구", "2"));
        assertThat(second.get("page").asInt()).isEqualTo(2);
        assertThat(second.get("items").isEmpty()).isTrue();
        assertThat(expectOk(search(host, "없는", null)).get("totalPages").asInt()).isZero();
    }

    @Test
    void 검색어는_2자부터_80자까지다() throws Exception {
        App host = host();

        expectOk(search(host, "가".repeat(80), null));
        expectInvalid(search(host, "가".repeat(81), null), "query");
        expectInvalid(search(host, " 가 ", null), "query");
        expectInvalid(host.get("/api/host/addresses"), "query");
        expectInvalid(search(host, "분당", "0"), "page");
        expectError(search(host, "분당", "a"), 400, "BAD_REQUEST");
    }

    @Test
    void 검색_서비스가_멈추면_일시_장애로_답한다() throws Exception {
        App host = host();
        addresses.setFailing(true);

        expectError(search(host, "분당", null), 503, "TEMPORARY_ERROR");
    }

    private HttpResponse<String> search(App host, String query, String page) throws Exception {
        return host.get("/api/host/addresses?query=" + URLEncoder.encode(query, StandardCharsets.UTF_8)
                + (page == null ? "" : "&page=" + page));
    }
}
