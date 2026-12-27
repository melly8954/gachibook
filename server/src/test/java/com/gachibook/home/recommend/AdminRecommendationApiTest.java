package com.gachibook.home.recommend;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.home.HomeTestBase;
import com.gachibook.support.ConcurrentRequests;
import com.gachibook.support.ConcurrentRequests.Sql;
import java.net.URLEncoder;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 추천 프로그램 관리 (010 A-17, home-api 3장) */
class AdminRecommendationApiTest extends HomeTestBase {

    @Test
    void 추가하면_맨_뒤에_붙는다() throws Exception {
        App host = host();
        long first = shown(host, "첫째");
        long second = shown(host, "둘째");
        recommended(first);

        JsonNode created = expectCreated(recommend(second));

        assertThat(created.propertyNames())
                .containsExactlyInAnyOrder("id", "program", "startsAt", "endsAt", "status", "version");
        assertThat(created.get("program").propertyNames())
                .containsExactlyInAnyOrder("id", "title", "hostActivityName");
        assertThat(created.at("/program/id").asLong()).isEqualTo(second);
        assertThat(created.at("/program/title").asString()).isEqualTo("둘째");
        assertThat(created.at("/program/hostActivityName").asString()).isEqualTo("흙과손");
        assertThat(created.get("startsAt").asString()).isEqualTo("2027-01-04T12:00:00+09:00");
        assertThat(created.get("status").asString()).isEqualTo("LIVE");
        assertThat(recommendations()).last().isEqualTo(created);
        assertThat(ids(home().get("recommendedPrograms"))).containsExactly(first, second);
    }

    @Test
    void 비공개는_넣을_수_있고_작성_중과_삭제된_것은_넣을_수_없다() throws Exception {
        App host = host();
        long hidden = shown(host, "비공개");
        expectOk(unpublish(host, hidden));
        long deleted = shown(host, "삭제");
        expectOk(unpublish(host, deleted));
        expectNull(delete(host, deleted));

        assertThat(expectCreated(recommend(hidden)).get("status").asString()).isEqualTo("PRIVATE");
        expectInvalid(recommend(created(host, titleOnly())), "programId");
        expectInvalid(recommend(deleted), "programId");
        expectInvalid(recommend(999999999), "programId");
    }

    @Test
    void 잘못된_입력은_칸마다_알린다() throws Exception {
        Map<String, Object> form = recommendationForm(shown(host(), "프로그램"));

        for (String field : List.of("programId", "startsAt", "endsAt")) {
            expectInvalid(staff.post(RECOMMENDATIONS, body(with(form, field, null))), field);
        }
        expectInvalid(staff.post(RECOMMENDATIONS, body(with(form, "endsAt", form.get("startsAt")))), "endsAt");
    }

    @Test
    void 같은_프로그램은_한_번만_넣는다() throws Exception {
        long program = shown(host(), "프로그램");
        recommended(program);
        expectError(recommend(program), 422, "RECOMMENDATION_DUPLICATED");
        assertThat(recommendations()).hasSize(1);
    }

    // 서비스의 확인을 통과한 뒤 DB 제약에 걸리는 경우
    @Test
    void 저장하는_순간_먼저_들어간_프로그램도_거절한다() throws Exception {
        long program = shown(host(), "프로그램");
        Sql other = Sql.of("""
                insert into recommended_program (program_id, starts_at, ends_at, display_order, version, created_at,
                                                 updated_at)
                values (%d, now(), now() + interval '1 day', 1, 0, now(), now())""".formatted(program));

        expectError(ConcurrentRequests.duringUncommitted(dataSource, other, () -> recommend(program)),
                422, "RECOMMENDATION_DUPLICATED");
        assertThat(recommendations()).hasSize(1);
    }

    @Test
    void 노출_기간을_고치면_전체를_돌려준다() throws Exception {
        App host = host();
        long first = recommended(shown(host, "첫째"));
        recommended(shown(host, "둘째"));
        Map<String, Object> form = Map.of("startsAt", time.instant().plus(DAY).toString(),
                "endsAt", time.instant().plus(DAY.multipliedBy(2)).toString(), "version", 0);

        JsonNode items = expectOk(staff.put(RECOMMENDATIONS + "/" + first, body(form))).get("items");

        assertThat(items).hasSize(2);
        assertThat(items.get(0).get("status").asString()).isEqualTo("UPCOMING");
        assertThat(items.get(0).get("version").asLong()).isEqualTo(1);
        expectError(staff.put(RECOMMENDATIONS + "/" + first, body(form)), 409, "CONFLICT_MODIFIED");
        expectInvalid(staff.put(RECOMMENDATIONS + "/" + first, body(with(form, "version", null))), "version");
        expectInvalid(staff.put(RECOMMENDATIONS + "/" + first, body(with(with(form, "version", 1),
                "endsAt", form.get("startsAt")))), "endsAt");
        expectError(staff.put(RECOMMENDATIONS + "/999999999", body(form)), 404, "NOT_FOUND");
    }

    @Test
    void 순서를_바꾸고_뒤늦은_요청은_거절한다() throws Exception {
        App host = host();
        for (String title : List.of("첫째", "둘째", "셋째")) {
            recommended(shown(host, title));
        }
        List<JsonNode> seen = recommendations();

        JsonNode items = expectOk(reorder(seen.reversed())).get("items");

        assertThat(titles(items)).containsExactly("셋째", "둘째", "첫째");
        assertThat(recommendations()).isEqualTo(items.valueStream().toList());
        expectError(reorder(List.of(seen.get(1), seen.get(0), seen.get(2))), 409, "CONFLICT_MODIFIED");
        // 그사이 추가된 항목이 빠진 요청
        recommended(shown(host, "넷째"));
        expectError(reorder(items.valueStream().toList()), 409, "CONFLICT_MODIFIED");
    }

    @Test
    void 두_운영자가_함께_순서를_바꾸면_하나만_된다() throws Exception {
        App host = host();
        for (String title : List.of("첫째", "둘째", "셋째")) {
            recommended(shown(host, title));
        }
        List<JsonNode> seen = recommendations();

        List<HttpResponse<String>> responses = ConcurrentRequests.together(List.of(() -> reorder(seen.reversed()),
                () -> reorder(List.of(seen.get(1), seen.get(2), seen.get(0)))));

        assertThat(responses).extracting(HttpResponse::statusCode).containsExactlyInAnyOrder(200, 409);
    }

    @Test
    void 뺀_프로그램은_다시_넣을_수_있다() throws Exception {
        long program = shown(host(), "프로그램");
        long id = recommended(program);

        expectError(staff.delete(RECOMMENDATIONS + "/" + id + "?version=9"), 409, "CONFLICT_MODIFIED");
        expectNull(staff.delete(RECOMMENDATIONS + "/" + id + "?version=0"));
        expectError(staff.delete(RECOMMENDATIONS + "/" + id + "?version=0"), 404, "NOT_FOUND");

        assertThat(recommendations()).isEmpty();
        recommended(program);
    }

    @Test
    void 제목이나_활동명으로_고를_프로그램을_찾는다() throws Exception {
        App host = host();
        shown(host, "주말 Pottery 클래스");
        time.advance(Duration.ofSeconds(1));
        long hidden = shown(host, Normalizer.normalize("나무 도마", Normalizer.Form.NFD));
        expectOk(unpublish(host, hidden));
        created(host, with(titleOnly(), "title", "작성 중 도마"));
        long deleted = shown(host, "삭제 도마");
        expectOk(unpublish(host, deleted));
        expectNull(delete(host, deleted));
        shown(approvedHost("b@example.com", "나무결"), "b@example.com", "100% 가죽 지갑");

        assertThat(options("도마")).hasSize(1);
        JsonNode option = options("도마").getFirst();
        assertThat(option.propertyNames()).containsExactlyInAnyOrder("id", "title", "hostActivityName", "visible");
        assertThat(option.get("id").asLong()).isEqualTo(hidden);
        assertThat(option.get("visible").asBoolean()).isFalse();
        assertThat(options("pottery").getFirst().get("visible").asBoolean()).isTrue();
        assertThat(options("흙과손")).extracting(item -> item.get("id").asLong()).hasSize(2).first()
                .isEqualTo(hidden);
        assertThat(options("나무결 지갑")).hasSize(1);
        assertThat(options("%")).hasSize(1);
        assertThat(options("없는 말")).isEmpty();
        assertThat(options("")).hasSize(3);
        expectInvalid(staff.get(OPTIONS + "?keyword=" + "a".repeat(101)), "keyword");
    }

    @Test
    void 고를_프로그램은_스무_개까지_준다() throws Exception {
        App host = host();
        long source = shown(host, "도자기");
        jdbc.sql("""
                insert into program (host_member_id, title, status, first_published_at, version, created_at, updated_at)
                select host_member_id, title, 'PRIVATE', first_published_at, 0, now(), now()
                  from program, generate_series(1, 20) where id = ?""").param(source).update();

        assertThat(options("도자기")).hasSize(20);
        // 일정이 없어도 상세는 보임
        long noSchedule = published(host, with(fullForm(), "title", "일정 없음"));
        assertThat(options("일정 없음").getFirst().get("id").asLong()).isEqualTo(noSchedule);
        assertThat(options("일정 없음").getFirst().get("visible").asBoolean()).isTrue();
    }

    private List<JsonNode> options(String keyword) throws Exception {
        return expectOk(staff.get(OPTIONS + "?keyword=" + URLEncoder.encode(keyword, StandardCharsets.UTF_8)))
                .get("items").valueStream().toList();
    }

    private static List<String> titles(JsonNode items) {
        return items.valueStream().map(item -> item.at("/program/title").asString()).toList();
    }
}
