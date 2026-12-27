package com.gachibook.home.banner;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.home.HomeTestBase;
import java.net.http.HttpResponse;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 배너 관리 (010 A-15, A-16, home-api 3장) */
class AdminBannerApiTest extends HomeTestBase {

    @Test
    void 등록한_배너를_상세와_목록과_홈에서_본다() throws Exception {
        long category = newCategory();
        Map<String, Object> form = with(bannerForm("CATEGORY", category), "altText", "  겨울 공예  ");

        JsonNode created = createdBanner(form);

        assertThat(created.propertyNames()).containsExactlyInAnyOrder("id", "image", "altText", "link", "startsAt",
                "endsAt", "displayOrder", "status", "version");
        assertThat(created.at("/image/imageId").asLong()).isEqualTo((long) form.get("imageId"));
        assertThat(created.at("/image/url").asString()).endsWith("-1600.jpg");
        assertThat(created.at("/image/width").asInt()).isEqualTo(1600);
        assertThat(created.at("/image/height").asInt()).isEqualTo(800);
        assertThat(created.get("altText").asString()).isEqualTo("겨울 공예");
        assertThat(created.get("link").propertyNames()).containsExactlyInAnyOrder("type", "id", "name", "visible");
        assertThat(created.at("/link/type").asString()).isEqualTo("CATEGORY");
        assertThat(created.at("/link/id").asLong()).isEqualTo(category);
        assertThat(created.at("/link/name").asString()).startsWith("시험-");
        assertThat(created.at("/link/visible").asBoolean()).isTrue();
        assertThat(created.get("startsAt").asString()).isEqualTo("2027-01-04T12:00:00+09:00");
        assertThat(created.get("status").asString()).isEqualTo("LIVE");
        assertThat(created.get("version").asLong()).isZero();
        assertThat(banner(created.get("id").asLong())).isEqualTo(created);

        JsonNode item = expectOk(staff.get(BANNERS)).get("items").get(0);
        assertThat(item.propertyNames()).containsExactlyInAnyOrderElementsOf(created.propertyNames());
        assertThat(item.at("/image/url").asString()).endsWith("-800.jpg");

        JsonNode shown = home().get("banners").get(0);
        assertThat(shown.propertyNames()).containsExactlyInAnyOrder("id", "imageUrl", "altText", "link");
        assertThat(shown.get("imageUrl").asString()).endsWith("-1600.jpg");
        assertThat(shown.get("link").propertyNames()).containsExactlyInAnyOrder("type", "id");
        assertThat(shown.at("/link/id").asLong()).isEqualTo(category);
    }

    @Test
    void 연결_대상마다_이름을_준다() throws Exception {
        long program = shown(host(), "주말 도자기");

        assertThat(banner(newBanner("PROGRAM", program)).at("/link/name").asString()).isEqualTo("주말 도자기");
        assertThat(banner(newBanner("NOTICE", publishedNotice())).at("/link/name").asString()).isEqualTo("연휴 안내");
        JsonNode none = banner(newBanner("NONE", null)).get("link");
        assertThat(none.get("id").isNull()).isTrue();
        assertThat(none.get("name").isNull()).isTrue();
        assertThat(none.get("visible").asBoolean()).isTrue();
    }

    @Test
    void 순서대로_보이고_같으면_먼저_등록한_것이_앞이다() throws Exception {
        assertThat(nextOrder()).isEqualTo(1);
        long second = createdBanner(with(bannerForm("NONE", null), "displayOrder", 7)).get("id").asLong();
        long third = createdBanner(with(bannerForm("NONE", null), "displayOrder", 7)).get("id").asLong();
        long first = createdBanner(with(bannerForm("NONE", null), "displayOrder", 2)).get("id").asLong();

        assertThat(nextOrder()).isEqualTo(8);
        assertThat(ids(expectOk(staff.get(BANNERS)).get("items"))).containsExactly(first, second, third);
        assertThat(ids(expectOk(staff.get(BANNERS + "?sort=displayOrder,asc")).get("items")))
                .containsExactly(first, second, third);
        assertThat(ids(home().get("banners"))).containsExactly(first, second, third);
        expectInvalid(staff.get(BANNERS + "?sort=displayOrder,desc"), "sort");
    }

    @Test
    void 처음_순서_값은_가장_큰_순서를_넘지_않는다() throws Exception {
        createdBanner(with(bannerForm("NONE", null), "displayOrder", 9999));

        assertThat(nextOrder()).isEqualTo(9999);
    }

    @Test
    void 수정하고_삭제한다() throws Exception {
        long id = newBanner("CATEGORY", newCategory());
        long notice = publishedNotice();

        JsonNode updated = expectOk(updateBanner(id, with(bannerForm("NOTICE", notice), "displayOrder", 3), 0));

        assertThat(updated.at("/link/type").asString()).isEqualTo("NOTICE");
        assertThat(updated.at("/link/id").asLong()).isEqualTo(notice);
        assertThat(updated.get("displayOrder").asInt()).isEqualTo(3);
        assertThat(updated.get("version").asLong()).isEqualTo(1);
        expectError(updateBanner(id, bannerForm("NONE", null), 0), 409, "CONFLICT_MODIFIED");
        expectInvalid(staff.put(BANNERS + "/" + id, body(bannerForm("NONE", null))), "version");

        expectError(staff.delete(BANNERS + "/" + id + "?version=0"), 409, "CONFLICT_MODIFIED");
        expectNull(staff.delete(BANNERS + "/" + id + "?version=1"));
        expectError(staff.get(BANNERS + "/" + id), 404, "NOT_FOUND");
        expectError(updateBanner(id, bannerForm("NONE", null), 1), 404, "NOT_FOUND");
    }

    @Test
    void 잘못된_입력은_칸마다_알린다() throws Exception {
        Map<String, Object> form = bannerForm("NONE", null);

        for (String field : List.of("imageId", "altText", "linkType", "startsAt", "endsAt", "displayOrder")) {
            expectInvalid(create(with(form, field, null)), field);
        }
        expectInvalid(create(with(form, "altText", "   ")), "altText");
        expectInvalid(create(with(form, "altText", "가".repeat(101))), "altText");
        expectInvalid(create(with(form, "displayOrder", 0)), "displayOrder");
        expectInvalid(create(with(form, "displayOrder", 10000)), "displayOrder");
        expectInvalid(create(with(form, "endsAt", form.get("startsAt"))), "endsAt");
        expectInvalid(create(with(form, "startsAt", "2027-01-04T03:00:01Z")), "startsAt");
        expectInvalid(create(with(form, "endsAt", "+10000-01-01T00:00:00Z")), "endsAt");
        expectInvalid(create(with(form, "imageId", newOperatorImage("NOTICE", 2000, 1000))), "imageId");
        expectInvalid(create(with(form, "imageId", 999999999)), "imageId");
        expectInvalid(create(with(with(with(form, "imageId", 999999999), "linkType", "PROGRAM"),
                "endsAt", form.get("startsAt"))), "imageId", "linkId", "endsAt");
        assertThat(count("banner")).isZero();
    }

    @Test
    void 비율이_다른_사진과_지난_기간은_저장된다() throws Exception {
        Map<String, Object> form = with(bannerForm("NONE", null), "imageId", newOperatorImage("BANNER", 500, 900));
        form = with(with(form, "startsAt", "2026-01-01T00:00:00Z"), "endsAt", "2026-01-02T00:00:00Z");

        assertThat(createdBanner(form).get("status").asString()).isEqualTo("ENDED");
    }

    @Test
    void 연결할_수_없는_대상은_거절한다() throws Exception {
        App host = host();
        long draft = created(host, titleOnly());
        long deleted = shown(host, "삭제");
        expectOk(unpublish(host, deleted));
        expectNull(delete(host, deleted));

        for (Object[] link : new Object[][] {{"PROGRAM", draft}, {"PROGRAM", deleted}, {"PROGRAM", 999999999L},
                {"PROGRAM", null}, {"CATEGORY", 999999999L}, {"CATEGORY", null}, {"NOTICE", null},
                {"NOTICE", newNotice("HOST", "PUBLISHED", time.instant())}, {"NONE", 1L}}) {
            assertThat(errorFields(expectError(create(bannerForm((String) link[0], (Long) link[1])), 400,
                    "VALIDATION_FAILED"))).as(Arrays.toString(link)).containsExactly("linkId");
        }
    }

    @Test
    void 지금_안_보이는_대상도_연결할_수_있다() throws Exception {
        App host = host();
        long hidden = shown(host, "비공개");
        expectOk(unpublish(host, hidden));
        long category = newCategory();
        hideCategory(category);

        for (long id : List.of(newBanner("PROGRAM", hidden), newBanner("CATEGORY", category),
                newBanner("NOTICE", newNotice("ALL", "DRAFT", null)))) {
            expectBanner(id, "TARGET_HIDDEN");
        }
    }

    @Test
    void 대상을_바꾸지_않는_수정은_대상을_다시_확인하지_않는다() throws Exception {
        App host = host();
        long program = shown(host, "곧 삭제");
        long toProgram = newBanner("PROGRAM", program);
        expectOk(unpublish(host, program));
        expectNull(delete(host, program));
        long notice = publishedNotice();
        long toNotice = newBanner("NOTICE", notice);
        change("update notice set audience = 'HOST' where id = ?", notice);

        assertThat(expectOk(updateBanner(toProgram, with(bannerForm("PROGRAM", program), "displayOrder", 5), 0))
                .get("status").asString()).isEqualTo("TARGET_HIDDEN");
        assertThat(expectOk(updateBanner(toNotice, with(bannerForm("NOTICE", notice), "displayOrder", 5), 0))
                .get("status").asString()).isEqualTo("TARGET_HIDDEN");
        expectInvalid(updateBanner(toNotice, bannerForm("PROGRAM", program), 1), "linkId");
    }

    private int nextOrder() throws Exception {
        return expectOk(staff.get(BANNERS + "/next-order")).get("displayOrder").asInt();
    }

    private HttpResponse<String> create(Map<String, Object> form) throws Exception {
        return staff.post(BANNERS, body(form));
    }
}
