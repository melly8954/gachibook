package com.gachibook.category;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.support.ConcurrentRequests;
import com.gachibook.support.ConcurrentRequests.Sql;
import com.gachibook.support.ProgramApiTestBase;
import java.net.http.HttpResponse;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 프로그램이 쓰는 카테고리 (003 FR-001, 006 research R10) */
class CategoryInUseTest extends ProgramApiTestBase {

    private static final String CATEGORIES = "/api/admin/categories";

    @Test
    void 숨긴_카테고리로는_바꿀_수_없고_그대로_두는_것은_된다() throws Exception {
        App host = host();
        Map<String, Object> form = fullForm();
        long id = created(host, form);
        long hidden = newCategory();
        hideCategory(hidden);

        expectInvalid(update(host, id, with(form, "categoryId", hidden)), "categoryId");
        expectInvalid(update(host, id, with(form, "categoryId", 0)), "categoryId");
        expectInvalid(create(host, with(titleOnly(), "categoryId", hidden)), "categoryId");

        hideCategory((long) form.get("categoryId"));
        assertThat(expectOk(update(host, id, with(form, "title", "새 제목"))).get("category").get("hidden")
                .asBoolean()).isTrue();
        expectOk(publish(host, id));
        expectOk(unpublish(host, id));
        expectOk(publish(host, id));
    }

    @Test
    void 쓰는_카테고리는_삭제할_수_없다() throws Exception {
        App host = host();
        Map<String, Object> form = fullForm();
        long category = (long) form.get("categoryId");
        long id = published(host, form);

        JsonNode error = expectError(deleteCategory(category), 422, "CATEGORY_IN_USE");
        assertThat(error.get("message").asString()).endsWith("습니다.");

        expectOk(unpublish(host, id));
        expectNull(delete(host, id));
        expectNull(deleteCategory(category));
        assertThat(programValue(id, "category_id", Long.class)).isNull();
    }

    @Test
    void 쓰는_프로그램_수를_알려_준다() throws Exception {
        App host = host();
        Map<String, Object> form = fullForm();
        long category = (long) form.get("categoryId");
        created(host, form);
        published(host, form);
        expectOk(unpublish(host, published(host, form)));
        long deleted = published(host, form);
        expectOk(unpublish(host, deleted));
        expectNull(delete(host, deleted));
        long unused = newCategory();

        Staff staff = staff(Role.CONTENT);
        JsonNode items = expectOk(staff.get(CATEGORIES)).get("items");
        expectCounts(find(items, category), 3, 1);
        expectCounts(find(items, unused), 0, 0);

        JsonNode item = find(items, category);
        JsonNode updated = expectOk(staff.put(CATEGORIES + "/" + category, body(Map.of("name",
                item.get("name").asString(), "icon", "MUSIC", "hidden", true, "version", 0))));
        expectCounts(updated, 3, 1);
        String order = body(Map.of("items", expectOk(staff.get(CATEGORIES)).get("items").valueStream()
                .map(each -> Map.of("id", each.get("id").asLong(), "version", each.get("version").asLong())).toList()));
        expectCounts(find(expectOk(staff.put(CATEGORIES + "/order", order)).get("items"), category), 3, 1);
    }

    @Test
    void 저장이_삭제를_기다리면_없는_카테고리로_답한다() throws Exception {
        App host = host();
        long category = newCategory();
        long id = created(host, titleOnly());
        Sql deleted = Sql.of("delete from category where id = " + category);

        expectInvalid(ConcurrentRequests.duringUncommitted(dataSource, deleted,
                () -> update(host, id, with(titleOnly(), "categoryId", category))), "categoryId");
        assertThat(programVersion(id)).isZero();
    }

    @Test
    void 삭제가_저장을_기다리면_쓰는_중으로_답한다() throws Exception {
        App host = host();
        long category = newCategory();
        long id = created(host, titleOnly());

        expectError(ConcurrentRequests.duringUncommitted(dataSource,
                Sql.of("select * from category where id = " + category + " for share"),
                Sql.of("update program set category_id = " + category + " where id = " + id),
                () -> deleteCategory(category)), 422, "CATEGORY_IN_USE");
        assertThat(programValue(id, "category_id", Long.class)).isEqualTo(category);
    }

    // 원본이 다른 카테고리로 바뀐 뒤 옛 카테고리가 지워지는 경우
    @Test
    void 복제가_삭제를_기다리면_다시_하게_한다() throws Exception {
        App host = host();
        Map<String, Object> form = fullForm();
        long id = created(host, form);
        Sql movedAndDeleted = connection -> {
            Sql.of("update program set category_id = " + newCategory()).run(connection);
            Sql.of("delete from category where id = " + form.get("categoryId")).run(connection);
        };

        expectError(ConcurrentRequests.duringUncommitted(dataSource, movedAndDeleted, () -> copy(host, id)),
                409, "CONFLICT_MODIFIED");
        assertThat(count("program")).isEqualTo(1);
    }

    // 원본이 그사이 삭제 표시되어도 복제본이 카테고리를 쓰는 경우
    @Test
    void 삭제가_복제를_기다리면_쓰는_중으로_답한다() throws Exception {
        App host = host();
        Map<String, Object> form = fullForm();
        long category = (long) form.get("categoryId");
        long source = published(host, form);
        expectOk(unpublish(host, source));
        long copy = created(host, titleOnly());

        expectError(ConcurrentRequests.duringUncommitted(dataSource,
                Sql.of("select * from category where id = " + category + " for share"),
                connection -> {
                    Sql.of("update program set category_id = " + category + " where id = " + copy).run(connection);
                    Sql.of("update program set deleted_at = now() where id = " + source).run(connection);
                }, () -> deleteCategory(category)), 422, "CATEGORY_IN_USE");
        assertThat(programValue(copy, "category_id", Long.class)).isEqualTo(category);
    }

    private HttpResponse<String> deleteCategory(long id) throws Exception {
        Staff staff = staff(Role.CONTENT);
        // CSRF 쿠키를 먼저 받음
        expectOk(staff.get(CATEGORIES));
        return staff.delete(CATEGORIES + "/" + id + "?version=0");
    }

    private static JsonNode find(JsonNode items, long id) {
        return items.valueStream().filter(item -> item.get("id").asLong() == id).findFirst().orElseThrow();
    }

    private static void expectCounts(JsonNode category, int programs, int published) {
        assertThat(category.get("programCount").asInt()).isEqualTo(programs);
        assertThat(category.get("publicProgramCount").asInt()).isEqualTo(published);
    }
}
