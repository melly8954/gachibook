package com.gachibook.home;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.EntityManagerFactory;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

/** 손님 홈 (010 시나리오 2, FR-004, research R7, R8) */
class HomeApiTest extends HomeTestBase {

    @Autowired
    EntityManagerFactory entityManagers;

    @Test
    void 아무것도_없으면_빈_목록이다() throws Exception {
        JsonNode home = home();

        assertThat(home.propertyNames())
                .containsExactlyInAnyOrder("banners", "recommendedPrograms", "upcomingPrograms");
        assertThat(home).allSatisfy(items -> assertThat(items.isArray() && items.isEmpty()).isTrue());
    }

    @Test
    void 보이는_추천만_순서대로_여섯_개까지_채운다() throws Exception {
        App host = host();
        List<Long> programs = new ArrayList<>();
        List<Long> rows = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            programs.add(shown(host, "프로그램 " + i));
            rows.add(recommended(programs.get(i)));
        }
        assertThat(ids(home().get("recommendedPrograms"))).isEqualTo(programs.subList(0, 6));
        assertThat(recommendationStatuses()).endsWith("LIVE", "OVER_LIMIT", "OVER_LIMIT", "OVER_LIMIT", "OVER_LIMIT");

        expectOk(unpublish(host, programs.get(0)));
        setPeriod("recommended_program", rows.get(2), DAY, DAY.multipliedBy(2));
        jdbc.sql("update program_schedule set cancelled_at = now(), cancel_reason = '사정' where program_id = ?")
                .param(programs.get(3)).update();

        assertThat(ids(home().get("recommendedPrograms"))).containsExactly(programs.get(1), programs.get(4),
                programs.get(5), programs.get(6), programs.get(7), programs.get(8));
        assertThat(recommendationStatuses()).containsExactly("PRIVATE", "LIVE", "UPCOMING", "NO_SCHEDULE", "LIVE",
                "LIVE", "LIVE", "LIVE", "LIVE", "OVER_LIMIT");
    }

    @Test
    void 추천_줄의_상태가_노출_중인_것과_홈이_같다() throws Exception {
        App host = host();
        List<Long> programs = new ArrayList<>();
        List<Long> rows = new ArrayList<>();
        for (int i = 0; i < 14; i++) {
            programs.add(shown(host, "프로그램 " + i));
            rows.add(recommended(programs.get(i)));
        }
        expectOk(unpublish(host, programs.get(0)));
        expectNull(delete(host, programs.get(0)));
        hideByOperator(programs.get(2), "신고");
        expectOk(unpublish(host, programs.get(3)));
        hideCategory(programValue(programs.get(4), "category_id", Long.class));
        setPeriod("recommended_program", rows.get(5), DAY.multipliedBy(-2), Duration.ZERO);
        setPeriod("recommended_program", rows.get(6), Duration.ofMinutes(1), DAY);
        jdbc.sql("delete from schedule_session where schedule_id in (select id from program_schedule where program_id = ?)")
                .param(programs.get(7)).update();
        jdbc.sql("delete from program_schedule where program_id = ?").param(programs.get(7)).update();
        // 시작 정각인 것은 보임
        setPeriod("recommended_program", rows.get(8), Duration.ZERO, DAY);
        // 여러 이유가 겹치면 앞의 이유
        expectOk(unpublish(host, programs.get(9)));
        setPeriod("recommended_program", rows.get(9), DAY, DAY.multipliedBy(2));

        assertThat(recommendationStatuses()).containsExactly("DELETED", "LIVE", "OPERATOR_HIDDEN", "PRIVATE",
                "CATEGORY_HIDDEN", "ENDED", "UPCOMING", "NO_SCHEDULE", "LIVE", "PRIVATE", "LIVE", "LIVE", "LIVE",
                "LIVE");
        assertSameAsHome();
        long extra = shown(host, "일곱째");
        recommended(extra);
        assertThat(recommendationStatuses()).last().isEqualTo("OVER_LIMIT");
        assertSameAsHome();
    }

    @Test
    void 신청_가능한_프로그램을_가까운_순으로_다섯_개_보인다() throws Exception {
        App host = host();
        newMember(GUEST);
        // 마감은 24시간 전
        newSchedule(published(host, fullForm()), Duration.ofHours(3));
        requestedBooking(GUEST, newSchedule(published(host, fullForm()), DAY.multipliedBy(2)), 10);
        List<Long> open = new ArrayList<>();
        for (int days : new int[] {8, 3, 7, 4, 6, 5}) {
            long id = published(host, fullForm());
            newSchedule(id, DAY.multipliedBy(days));
            open.add(id);
        }

        List<Long> shown = ids(home().get("upcomingPrograms"));

        assertThat(shown).containsExactly(open.get(1), open.get(3), open.get(5), open.get(4), open.get(2));
        JsonNode listed = expectOk(get("/api/programs?bookableOnly=true")).get("items");
        assertThat(shown).isEqualTo(ids(listed).subList(0, 5));
        assertThat(home().get("upcomingPrograms").get(0)).isEqualTo(listed.get(0));
    }

    @Test
    void 추천_수가_늘어도_조회_수가_같다() throws Exception {
        App host = host();
        recommended(shown(host, "하나"));
        newBanner("NONE", null);
        long one = statementsOfHome();
        for (int i = 0; i < 5; i++) {
            recommended(shown(host, "더 " + i));
            newBanner("NONE", null);
        }

        assertThat(home().get("recommendedPrograms")).hasSize(6);
        assertThat(statementsOfHome()).isEqualTo(one);
    }

    private void assertSameAsHome() throws Exception {
        List<Long> live = recommendations().stream().filter(row -> row.get("status").asString().equals("LIVE"))
                .map(row -> row.at("/program/id").asLong()).toList();
        assertThat(live).isNotEmpty();
        assertThat(ids(home().get("recommendedPrograms"))).isEqualTo(live);
    }

    private long statementsOfHome() throws Exception {
        Statistics statistics = entityManagers.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        try {
            statistics.clear();
            home();
            return statistics.getPrepareStatementCount();
        } finally {
            statistics.setStatisticsEnabled(false);
        }
    }
}
