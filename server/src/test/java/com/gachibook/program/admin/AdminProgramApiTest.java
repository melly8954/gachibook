package com.gachibook.program.admin;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.program.ConfirmMode;
import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.support.BookingApiTestBase;
import jakarta.persistence.EntityManagerFactory;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

/** 운영자의 프로그램 조회 (011 FR-001, A-10, A-11, research R4, R5, R10) */
class AdminProgramApiTest extends BookingApiTestBase {

    @Autowired
    EntityManagerFactory entityManagers;

    private App host;
    private Staff staff;

    @BeforeEach
    void login() throws Exception {
        host = host();
        staff = staff(Role.OPERATIONS);
    }

    @Test
    void 여러_호스트의_프로그램이_등록_최신순이다() throws Exception {
        Map<String, Object> form = fullForm();
        long first = published(host, form);
        time.advance(Duration.ofMinutes(1));
        long second = created(approvedHost("b@example.com", "나무 공방"), titleOnly());

        JsonNode page = list("");

        assertThat(ids(page)).containsExactly(second, first);
        assertThat(ids(list("?sort=createdAt,asc"))).containsExactly(first, second);
        JsonNode row = page.at("/items/1");
        assertThat(row.propertyNames()).containsExactlyInAnyOrder("id", "title", "coverImageUrl", "hostMemberId",
                "hostActivityName", "categoryName", "categoryHidden", "status", "guestVisibility", "createdAt",
                "deletedAt");
        assertThat(row.get("hostMemberId").asLong()).isEqualTo(memberId(EMAIL));
        assertThat(row.get("hostActivityName").asString()).isEqualTo("흙과손");
        assertThat(row.get("categoryName").asString()).startsWith("시험-");
        assertThat(row.get("coverImageUrl").asString()).endsWith(".jpg");
        assertThat(row.get("createdAt").asString()).isEqualTo("2027-01-05T12:00:00+09:00");
        assertThat(row.get("deletedAt").isNull()).isTrue();
        JsonNode draft = page.at("/items/0");
        for (String empty : List.of("coverImageUrl", "categoryName", "guestVisibility")) {
            assertThat(draft.get(empty).isNull()).as(empty).isTrue();
        }
        expectInvalid(staff.get(ADMIN_PROGRAMS + "?sort=title,asc"), "sort");
    }

    @Test
    void 조건으로_거른다() throws Exception {
        Map<String, Object> form = fullForm();
        long draft = created(host, with(titleOnly(), "title", "Clay 100% 체험"));
        long shown = published(host, form);
        long unpublished = published(host, fullForm());
        expectOk(unpublish(host, unpublished));
        long hidden = published(host, fullForm());
        expectNull(hide(staff, hidden, "사유"));
        long deleted = published(host, fullForm());
        expectOk(unpublish(host, deleted));
        expectNull(delete(host, deleted));
        // 등록일의 끝을 확인하려고 한국 시각의 하루 양 끝으로 옮김
        createdAt(draft, "2027-01-01T23:59:59+09:00");
        createdAt(shown, "2027-01-02T00:00:00+09:00");
        createdAt(unpublished, "2027-01-02T23:59:59+09:00");
        createdAt(hidden, "2027-01-03T00:00:00+09:00");

        assertThat(ids(list(""))).containsExactly(hidden, unpublished, shown, draft);
        assertThat(ids(list("?tab=DELETED"))).containsExactly(deleted);
        assertThat(list("?tab=DELETED").at("/items/0/deletedAt").asString()).isEqualTo("2027-01-05T12:00:00+09:00");
        assertThat(ids(list("?status=DRAFT"))).containsExactly(draft);
        assertThat(ids(list("?status=PUBLIC"))).containsExactly(shown);
        assertThat(ids(list("?status=PRIVATE"))).containsExactly(unpublished);
        assertThat(ids(list("?status=OPERATOR_HIDDEN"))).containsExactly(hidden);
        assertThat(ids(list("?categoryId=" + form.get("categoryId")))).containsExactly(shown);
        assertThat(ids(list("?title=" + encoded(" clay 100% ")))).containsExactly(draft);
        assertThat(ids(list("?createdFrom=2027-01-02&createdTo=2027-01-02"))).containsExactly(unpublished, shown);
        assertThat(ids(list("?activityName=" + encoded("과 손") + "&status=PUBLIC"))).containsExactly(shown);
        assertThat(ids(list("?activityName=" + encoded("나무")))).isEmpty();
        expectError(staff.get(ADMIN_PROGRAMS + "?status=DELETED"), 400, "BAD_REQUEST");
    }

    @Test
    void 손님에게_보이는지가_호스트_화면과_같다() throws Exception {
        Map<String, Object> form = fullForm();
        long categoryHidden = published(host, form);
        newSchedule(categoryHidden, DAY);
        hideCategory((long) form.get("categoryId"));
        long noSchedule = published(host, fullForm());
        newSchedule(noSchedule, Duration.ofHours(-1));
        long visible = published(host, fullForm());
        newSchedule(visible, DAY);
        long hidden = published(host, fullForm());
        newSchedule(hidden, DAY);
        expectNull(hide(staff, hidden, "사유"));

        JsonNode page = list("");

        for (JsonNode row : page.get("items")) {
            assertThat(row.get("guestVisibility")).as(row.toString())
                    .isEqualTo(detail(host, row.get("id").asLong()).get("guestVisibility"));
        }
        assertThat(page.get("items").valueStream()
                .filter(row -> !row.get("guestVisibility").isNull())
                .map(row -> row.get("id").asLong() + " " + row.get("guestVisibility").asString()))
                .containsExactlyInAnyOrder(visible + " VISIBLE", noSchedule + " NO_UPCOMING_SCHEDULE",
                        categoryHidden + " CATEGORY_HIDDEN");
        assertThat(page.get("items").valueStream().filter(row -> row.get("categoryHidden").asBoolean())
                .map(row -> row.get("id").asLong())).containsExactly(categoryHidden);
    }

    @Test
    void 행이_늘어도_질의_수가_같다() throws Exception {
        published(host, fullForm());
        // 처음 부를 때만 하는 조회를 뺌
        statementsOfList();
        long one = statementsOfList();
        for (int i = 0; i < 4; i++) {
            newSchedule(published(host, fullForm()), DAY);
        }

        assertThat(statementsOfList()).isEqualTo(one);
    }

    @Test
    void 상세는_호스트가_보는_내용에_운영자의_것을_더한다() throws Exception {
        long id = published(host, singleForm(ConfirmMode.APPROVAL));
        newMember(GUEST);
        requestedBooking(GUEST, newSchedule(id, DAY), 1);

        JsonNode admin = program(id);
        JsonNode seen = detail(host, id);

        List<String> shared = seen.propertyNames().stream().filter(name -> !name.equals("version")).toList();
        for (String field : shared) {
            assertThat(admin.get(field)).as(field).isEqualTo(seen.get(field));
        }
        assertThat(admin.propertyNames()).hasSize(shared.size() + 5).doesNotContain("version")
                .contains("hostMemberId", "hostActivityName", "createdAt", "deletedAt", "availableActions");
        assertThat(admin.get("hasActiveBooking").asBoolean()).isTrue();
        assertThat(admin.get("hostActivityName").asString()).isEqualTo("흙과손");
        assertThat(actions(admin)).containsExactly("HIDE");
        expectError(staff.get(ADMIN_PROGRAMS + "/0"), 404, "NOT_FOUND");
    }

    @Test
    void 상태마다_할_수_있는_처리가_보이고_삭제된_것도_열린다() throws Exception {
        assertThat(actions(program(created(host, titleOnly())))).isEmpty();
        Map<String, Object> form = fullForm();
        long id = published(host, form);
        expectOk(unpublish(host, id));
        assertThat(actions(program(id))).containsExactly("HIDE");
        expectNull(hide(staff, id, "신고된 내용"));
        assertThat(actions(program(id))).containsExactly("RELEASE");
        assertThat(program(id).get("operatorHiddenReason").asString()).isEqualTo("신고된 내용");

        expectNull(delete(host, id));
        jdbc.sql("update program set category_id = null where id = ?").param(id).update();

        JsonNode deleted = program(id);
        assertThat(actions(deleted)).isEmpty();
        assertThat(deleted.get("deletedAt").asString()).isEqualTo("2027-01-05T12:00:00+09:00");
        assertThat(deleted.get("category").isNull()).isTrue();
        assertThat(deleted.get("guestVisibility").isNull()).isTrue();
        assertThat(list("?tab=DELETED").at("/items/0/categoryName").isNull()).isTrue();
    }

    @Test
    void 일정을_탭마다_본다() throws Exception {
        long id = published(host, singleForm(ConfirmMode.AUTO));
        ProgramSchedule later = newSchedule(id, DAY.multipliedBy(3));
        ProgramSchedule sooner = newSchedule(id, DAY);
        ProgramSchedule past = newSchedule(id, DAY.negated());
        ProgramSchedule cancelled = newSchedule(id, DAY.multipliedBy(2));
        cancelSchedule(cancelled);

        assertThat(ids(schedules(id, ""))).containsExactly(sooner.getId(), later.getId());
        assertThat(ids(schedules(id, "?tab=PAST"))).containsExactly(past.getId());
        assertThat(ids(schedules(id, "?tab=CANCELLED"))).containsExactly(cancelled.getId());
        assertThat(schedules(id, "")).isEqualTo(expectOk(host.get(schedulesOf(id))));

        expectOk(unpublish(host, id));
        expectNull(delete(host, id));
        assertThat(ids(schedules(id, "?tab=PAST"))).containsExactly(past.getId());
        expectError(staff.get(ADMIN_PROGRAMS + "/0/schedules"), 404, "NOT_FOUND");
    }

    @Test
    void 고를_카테고리에는_숨긴_것도_있다() throws Exception {
        long shown = newCategory();
        long hidden = newCategory();
        hideCategory(hidden);

        JsonNode categories = expectOk(staff.get(ADMIN_PROGRAMS + "/filter-options")).get("categories");

        assertThat(categories.get(0).propertyNames()).containsExactlyInAnyOrder("id", "name", "hidden");
        assertThat(categories.valueStream().map(row -> row.get("id").asLong() + " " + row.get("hidden").asBoolean()))
                .containsSubsequence(shown + " false", hidden + " true");
        assertThat(categories.valueStream().map(row -> row.get("id").asLong())).containsExactlyElementsOf(
                jdbc.sql("select id from category order by display_order, id").query(Long.class).list());
    }

    // 011 research R5: 삭제 예정 시각이 지났으면 지워지기 전이어도 탈퇴한 회원
    @Test
    void 탈퇴한_호스트는_활동명이_보이지_않고_찾아지지_않는다() throws Exception {
        long id = created(host, titleOnly());
        expectOk(withdraw(host));
        assertThat(program(id).get("hostActivityName").asString()).isEqualTo("흙과손");

        time.advance(Duration.ofDays(7));
        staff = staff(Role.OPERATIONS);

        assertThat(program(id).get("hostActivityName").isNull()).isTrue();
        assertThat(list("").at("/items/0/hostActivityName").isNull()).isTrue();
        assertThat(ids(list("?activityName=" + encoded("흙과손")))).isEmpty();
    }

    @Test
    void 개인정보를_지운_호스트의_프로그램도_열린다() throws Exception {
        long id = published(host, fullForm());
        newSchedule(id, DAY.negated());
        expectOk(unpublish(host, id));
        // 006 research R9의 기록만 남긴 모양
        jdbc.sql("""
                update program set deleted_at = now(), intro = null, category_id = null, road_address = null,
                       detail_address = null, zip_code = null, region_code = null, sido = null, sigungu = null,
                       price = null, level = null, inclusions = null, materials = null, confirm_mode = null,
                       max_party_size = null, booking_close_hours = null where id = ?""").param(id).update();
        jdbc.sql("delete from program_image").update();
        long memberId = memberId(EMAIL);
        jdbc.sql("delete from host").update();
        erase(memberId);

        JsonNode found = program(id);
        assertThat(found.get("title").asString()).isEqualTo("4주 도자기 정규반");
        assertThat(found.get("hostActivityName").isNull()).isTrue();
        assertThat(found.get("roadAddress").isNull()).isTrue();
        assertThat(found.get("images")).isEmpty();
        assertThat(ids(list("?tab=DELETED"))).containsExactly(id);
    }

    private long statementsOfList() throws Exception {
        Statistics statistics = entityManagers.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        try {
            statistics.clear();
            list("");
            return statistics.getPrepareStatementCount();
        } finally {
            statistics.setStatisticsEnabled(false);
        }
    }

    private void createdAt(long id, String at) {
        jdbc.sql("update program set created_at = ?::timestamptz where id = ?").params(at, id).update();
    }

    private JsonNode list(String query) throws Exception {
        return expectOk(staff.get(ADMIN_PROGRAMS + query));
    }

    private JsonNode program(long id) throws Exception {
        return expectOk(staff.get(ADMIN_PROGRAMS + "/" + id));
    }

    private JsonNode schedules(long id, String query) throws Exception {
        return expectOk(staff.get(ADMIN_PROGRAMS + "/" + id + "/schedules" + query));
    }

    private static List<Long> ids(JsonNode page) {
        return page.get("items").valueStream().map(row -> row.get("id").asLong()).toList();
    }

    private static List<String> actions(JsonNode program) {
        return program.get("availableActions").valueStream().map(JsonNode::asString).toList();
    }

    private static String encoded(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
