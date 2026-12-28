package com.gachibook.program.search;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.EntityManagerFactory;
import java.util.List;
import java.util.Map;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

/** 프로그램 카드 (007 spec "프로그램 카드", program-search-api 2장) */
class ProgramCardTest extends ProgramSearchTestBase {

    @Autowired
    EntityManagerFactory entityManagers;

    @Test
    void 카드에_보일_값을_준다() throws Exception {
        App host = host();
        long image = newImage();
        jdbc.sql("update stored_image set resized = true where id = ?").param(image).update();
        Map<String, Object> form = with(fullForm(), "imageIds", List.of(image, newImage()));
        long id = shown(host, form, DAY.multipliedBy(4));

        JsonNode card = search("").get("items").get(0);

        assertThat(card.propertyNames()).containsExactlyInAnyOrder("id", "title", "hostActivityName",
                "coverImageUrl", "category", "regionName", "level", "durationMinutes", "price", "schedule", "otherScheduleCount", "badges");
        assertThat(card.get("id").asLong()).isEqualTo(id);
        assertThat(card.get("title").asString()).isEqualTo("4주 도자기 정규반");
        assertThat(card.get("hostActivityName").asString()).isEqualTo("흙과손");
        assertThat(card.get("coverImageUrl").asString()).endsWith("-800.jpg");
        assertThat(card.get("category").propertyNames()).containsExactlyInAnyOrder("id", "name", "icon");
        assertThat(card.at("/category/id").asLong()).isEqualTo((long) form.get("categoryId"));
        assertThat(card.get("regionName").asString()).isEqualTo("성남시 분당구");
        assertThat(card.get("level").asString()).isEqualTo("BEGINNER");
        assertThat(card.get("durationMinutes").asInt()).isEqualTo(150);
        assertThat(card.get("price").asInt()).isEqualTo(180000);
        assertThat(card.get("schedule").propertyNames())
                .containsExactlyInAnyOrder("firstStartAt", "status", "remainingSeats");
        assertThat(card.at("/schedule/firstStartAt").asString()).isEqualTo("2027-01-09T12:00:00+09:00");
        assertThat(card.at("/schedule/status").asString()).isEqualTo("OPEN");
        assertThat(card.at("/schedule/remainingSeats").asInt()).isEqualTo(10);
        assertThat(card.get("otherScheduleCount").asInt()).isZero();
        assertThat(card.get("badges")).isEmpty();
    }

    @Test
    void 신청_가능한_가장_가까운_일정과_나머지_신청_가능한_일정_수를_보인다() throws Exception {
        long id = shown(host(), fullForm(), HOUR, DAY.multipliedBy(5), DAY.multipliedBy(2), DAY.multipliedBy(3));
        cancelSchedule(newSchedule(id, DAY.multipliedBy(4)));

        JsonNode card = search("").get("items").get(0);

        assertThat(card.at("/schedule/firstStartAt").asString()).isEqualTo("2027-01-07T12:00:00+09:00");
        assertThat(card.at("/schedule/status").asString()).isEqualTo("OPEN");
        assertThat(card.get("otherScheduleCount").asInt()).isEqualTo(2);
        assertThat(texts(card.get("badges"))).containsExactly("DEADLINE_SOON");
    }

    @Test
    void 모두_마감이면_가장_가까운_시작_전_일정과_나머지_수를_보인다() throws Exception {
        shown(host(), fullForm(), HOUR.multipliedBy(3), HOUR, HOUR.negated());

        JsonNode card = search("").get("items").get(0);

        assertThat(card.at("/schedule/firstStartAt").asString()).isEqualTo("2027-01-05T13:00:00+09:00");
        assertThat(card.at("/schedule/status").asString()).isEqualTo("CLOSED");
        assertThat(card.get("otherScheduleCount").asInt()).isEqualTo(1);
        assertThat(texts(card.get("badges"))).containsExactly("CLOSED");
    }

    @Test
    void 시군구가_없는_지역은_시도를_보인다() throws Exception {
        shown(host(), with(fullForm(), "roadAddress", SEJONG), DAY);

        assertThat(search("").get("items").get(0).get("regionName").asString()).isEqualTo("세종특별자치시");
    }

    @Test
    void 프로그램마다_따로_조회하지_않는다() throws Exception {
        App host = host();
        shown(host, fullForm(), DAY, DAY.multipliedBy(2));
        long one = statementsOfSearch();
        for (int i = 0; i < 9; i++) {
            shown(host, fullForm(), DAY, DAY.multipliedBy(2));
        }

        assertThat(statementsOfSearch()).isEqualTo(one);
    }

    private long statementsOfSearch() throws Exception {
        Statistics statistics = entityManagers.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        try {
            statistics.clear();
            search("");
            return statistics.getPrepareStatementCount();
        } finally {
            statistics.setStatisticsEnabled(false);
        }
    }
}
