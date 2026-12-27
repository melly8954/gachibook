package com.gachibook.home;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.member.withdrawal.MemberPurgeJob;
import com.gachibook.program.ConfirmMode;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

/** 배너와 추천이 가리키는 대상의 삭제 (010 research R2, 004 SC-001) */
class HomeTargetDeletionTest extends HomeTestBase {

    @Autowired
    MemberPurgeJob purge;

    @Test
    void 호스트의_개인정보를_지워도_배너와_추천이_막지_않는다() throws Exception {
        App host = host();
        App guest = loggedIn(GUEST);
        long booked = published(host, singleForm(ConfirmMode.APPROVAL));
        long booking = requestedBooking(GUEST, newSchedule(booked, DAY.multipliedBy(5)), 1);
        expectOk(cancel(guest, booking, Map.of("reasonCode", "OTHER", "reasonText", "사정")));
        long unbooked = published(host, fullForm());
        long other = shown(approvedHost("b@example.com", "나무결"), "b@example.com", "남는 프로그램");
        long toBooked = newBanner("PROGRAM", booked);
        long toUnbooked = newBanner("PROGRAM", unbooked);
        long kept = recommended(booked);
        recommended(unbooked);
        long last = recommended(other);
        expectOk(unpublish(host, booked));
        expectOk(unpublish(host, unbooked));

        expectOk(withdraw(host));
        time.advance(Duration.ofDays(7));
        purge.run();

        staff = staff(Role.CONTENT);
        assertThat(jdbc.sql("select id from program order by id").query(Long.class).list())
                .containsExactly(booked, other);
        for (long id : List.of(toBooked, toUnbooked)) {
            setPeriod("banner", id, DAY.negated(), DAY);
            expectBanner(id, "TARGET_HIDDEN");
        }
        JsonNode link = banner(toUnbooked).get("link");
        assertThat(link.get("type").asString()).isEqualTo("PROGRAM");
        assertThat(link.get("id").isNull()).isTrue();
        assertThat(link.get("name").isNull()).isTrue();
        assertThat(link.get("visible").asBoolean()).isFalse();
        JsonNode moved = expectOk(updateBanner(toUnbooked, with(bannerForm("PROGRAM", null), "displayOrder", 9), 0));
        assertThat(moved.get("displayOrder").asInt()).isEqualTo(9);
        assertThat(moved.get("status").asString()).isEqualTo("TARGET_HIDDEN");

        List<JsonNode> rows = recommendations();
        assertThat(rows).extracting(row -> row.get("id").asLong()).containsExactly(kept, last);
        assertThat(rows.getFirst().get("status").asString()).isEqualTo("DELETED");
        assertThat(rows.getFirst().at("/program/hostActivityName").isNull()).isTrue();
        List<JsonNode> reordered = expectOk(reorder(rows.reversed())).get("items").valueStream().toList();
        assertThat(reordered).extracting(row -> row.get("id").asLong()).containsExactly(last, kept);
        expectNull(staff.delete(RECOMMENDATIONS + "/" + kept + "?version="
                + reordered.getLast().get("version").asLong()));
        assertThat(recommendations()).hasSize(1);
    }

    @Test
    void 카테고리와_작성_중_공지를_지워도_배너는_남는다() throws Exception {
        long category = newCategory();
        long notice = newNotice("ALL", "DRAFT", null);
        long toCategory = newBanner("CATEGORY", category);
        long toNotice = newBanner("NOTICE", notice);

        expectNull(staff.delete("/api/admin/categories/" + category + "?version=0"));
        expectNull(staff.delete("/api/admin/notices/" + notice + "?version=0"));

        for (long id : List.of(toCategory, toNotice)) {
            expectBanner(id, "TARGET_HIDDEN");
            String type = banner(id).at("/link/type").asString();
            assertThat(expectOk(updateBanner(id, with(bannerForm(type, null), "displayOrder", 4), 0))
                    .get("displayOrder").asInt()).isEqualTo(4);
        }
    }
}
