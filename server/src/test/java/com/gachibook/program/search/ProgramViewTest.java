package com.gachibook.program.search;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 프로그램 상세 (007 C-03, research R5, R6, program-search-api 3장) */
class ProgramViewTest extends ProgramSearchTestBase {

    @Test
    void 손님에게_보일_내용만_준다() throws Exception {
        App host = host();
        long id = published(host, fullForm());

        JsonNode view = view(id);

        assertThat(view.propertyNames()).containsExactlyInAnyOrder("id", "title", "intro", "images",
                "previewImageUrl", "category", "type", "level", "durationMinutes", "price", "confirmMode",
                "maxPartySize",
                "inclusions", "materials", "place", "host", "schedules");
        assertThat(view.get("type").asString()).isEqualTo("COURSE");
        assertThat(view.get("confirmMode").asString()).isEqualTo("APPROVAL");
        assertThat(view.get("inclusions").asString()).isEqualTo("흙, 유약");
        assertThat(view.get("place").propertyNames())
                .containsExactlyInAnyOrder("roadAddress", "detailAddress", "regionName");
        assertThat(view.at("/place/roadAddress").asString()).isEqualTo(ADDRESS);
        assertThat(view.at("/place/detailAddress").asString()).isEqualTo("2층");
        assertThat(view.at("/place/regionName").asString()).isEqualTo("성남시 분당구");
        assertThat(view.get("host").propertyNames())
                .containsExactlyInAnyOrder("id", "activityName", "intro", "profileImageUrl", "activeSince",
                        "spaceImageUrls");
        assertThat(view.at("/host/activeSince").asString()).isEqualTo("2027-01");
        assertThat(view.at("/host/spaceImageUrls")).isEmpty();
        assertThat(view.at("/host/activityName").asString()).isEqualTo("흙과손");
        assertThat(view.at("/host/profileImageUrl").isNull()).isTrue();
        // 005 FR-005: 연락처와 사업자 정보는 로그인 없이 보이지 않음
        assertThat(view.toString()).doesNotContain("021234567", "흙과손 공방",
                jdbc.sql("select business_number from host").query(String.class).single(), "김가치", "memberId",
                "version");
    }

    @Test
    void 일정이_없어도_내용을_보인다() throws Exception {
        App host = host();
        long id = shown(host, fullForm(), HOUR.negated());
        cancelSchedule(newSchedule(id, DAY));

        assertThat(view(id).get("schedules")).isEmpty();
    }

    @Test
    void 시작_전_일정을_가까운_순으로_회차와_함께_준다() throws Exception {
        App host = host();
        long id = published(host, fullForm());
        long later = newSchedule(id, DAY.multipliedBy(3), DAY.multipliedBy(10), DAY.multipliedBy(17)).getId();
        long closed = newSchedule(id, HOUR, DAY.multipliedBy(7)).getId();
        newSchedule(id, HOUR.negated(), DAY);

        JsonNode schedules = view(id).get("schedules");

        assertThat(schedules.valueStream().map(schedule -> schedule.get("id").asLong()))
                .containsExactly(closed, later);
        assertThat(schedules.get(0).propertyNames())
                .containsExactlyInAnyOrder("id", "status", "remainingSeats", "sessions");
        assertThat(schedules.get(0).get("status").asString()).isEqualTo("CLOSED");
        assertThat(schedules.get(1).get("status").asString()).isEqualTo("OPEN");
        assertThat(schedules.get(1).get("remainingSeats").asInt()).isEqualTo(10);
        assertThat(texts(schedules.get(1).get("sessions"))).containsExactly("2027-01-08T12:00:00+09:00",
                "2027-01-15T12:00:00+09:00", "2027-01-22T12:00:00+09:00");
    }

    @Test
    void 사진은_순서대로_크게_주고_미리보기는_작게_준다() throws Exception {
        App host = host();
        long first = newImage();
        long second = newImage();
        jdbc.sql("update stored_image set resized = true, width = 3200, height = 1600 where id = ?").param(second)
                .update();
        long id = published(host, with(fullForm(), "imageIds", List.of(second, first)));

        JsonNode view = view(id);

        JsonNode large = view.get("images").get(0);
        assertThat(large.propertyNames()).containsExactlyInAnyOrder("url", "width", "height");
        assertThat(large.get("url").asString()).endsWith("-1600.jpg");
        assertThat(large.get("width").asInt()).isEqualTo(1600);
        assertThat(large.get("height").asInt()).isEqualTo(800);
        assertThat(view.get("images").get(1).get("width").asInt()).isEqualTo(40);
        assertThat(view.get("previewImageUrl").asString()).endsWith("-800.jpg");
    }

    @Test
    void 고친_호스트_소개와_사진이_바로_보인다() throws Exception {
        App host = host();
        long id = published(host, fullForm());
        Map<String, Object> form = profileForm(host);
        form.put("intro", "새 소개");
        form.put("profileImageId", uploaded(host, "PROFILE"));
        form.put("spaceImageIds", List.of(uploaded(host, "PROFILE")));
        expectOk(host.put(PROFILE, body(form)));

        JsonNode shown = view(id).get("host");

        assertThat(shown.get("intro").asString()).isEqualTo("새 소개");
        assertThat(shown.get("profileImageUrl").asString()).endsWith("-800.jpg");
        assertThat(texts(shown.get("spaceImageUrls"))).singleElement().asString().endsWith("-800.jpg");
    }

    @Test
    void 공개한_적이_있지만_볼_수_없으면_카테고리를_알린다() throws Exception {
        App host = host();
        Map<String, Object> form = fullForm();
        long unpublished = published(host, form);
        expectOk(unpublish(host, unpublished));
        long byOperator = published(host, form);
        hideByOperator(byOperator, "신고된 내용");
        long deleted = published(host, form);
        expectOk(unpublish(host, deleted));
        expectOk(delete(host, deleted));

        for (long id : new long[] {unpublished, byOperator, deleted}) {
            JsonNode error = expectError(get(SEARCH + "/" + id), 404, "PROGRAM_UNAVAILABLE");
            assertThat(error.at("/details/categoryId").asLong()).isEqualTo((long) form.get("categoryId"));
            assertThat(error.toString()).doesNotContain("신고된 내용");
        }
    }

    @Test
    void 카테고리가_숨겨졌거나_지워졌으면_카테고리를_알리지_않는다() throws Exception {
        App host = host();
        Map<String, Object> form = fullForm();
        long hidden = published(host, form);
        hideCategory((long) form.get("categoryId"));
        long removed = published(host, fullForm());
        expectOk(unpublish(host, removed));
        jdbc.sql("update program set category_id = null where id = ?").param(removed).update();

        for (long id : new long[] {hidden, removed}) {
            JsonNode error = expectError(get(SEARCH + "/" + id), 404, "PROGRAM_UNAVAILABLE");
            assertThat(error.at("/details/categoryId").isNull()).isTrue();
        }
    }

    @Test
    void 공개한_적이_없거나_없는_프로그램은_찾을_수_없다() throws Exception {
        long draft = created(host(), fullForm());

        expectError(get(SEARCH + "/" + draft), 404, "NOT_FOUND");
        expectError(get(SEARCH + "/0"), 404, "NOT_FOUND");
    }

    private JsonNode view(long id) throws Exception {
        return expectOk(get(SEARCH + "/" + id));
    }
}
