package com.gachibook.program;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.BookingApiTestBase;
import jakarta.persistence.EntityManagerFactory;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

/** 호스트의 프로그램 목록 (006 H-03, program-api 1장) */
class ProgramListTest extends BookingApiTestBase {

    @Autowired
    EntityManagerFactory entityManagers;

    // 겹치는 구간은 저장되지 않아, 남겨 두면 구간을 만드는 다른 테스트가 실패함
    @AfterEach
    void clearPriceRanges() {
        jdbc.sql("delete from price_range").update();
    }

    @Test
    void 상태로_거른다() throws Exception {
        App host = host();
        long draft = created(host, titleOnly());
        long shown = published(host, fullForm());
        long hiddenByHost = published(host, fullForm());
        expectOk(unpublish(host, hiddenByHost));
        long hiddenByOperator = published(host, fullForm());
        hideByOperator(hiddenByOperator, "사유");

        assertThat(ids(host, "?status=DRAFT")).containsExactly(draft);
        assertThat(ids(host, "?status=PUBLIC")).containsExactly(shown);
        assertThat(ids(host, "?status=PRIVATE")).containsExactly(hiddenByHost);
        assertThat(ids(host, "?status=OPERATOR_HIDDEN")).containsExactly(hiddenByOperator);
        assertThat(ids(host, "?status=DRAFT&status=OPERATOR_HIDDEN")).containsExactly(hiddenByOperator, draft);
        assertThat(ids(host, "")).hasSize(4);
        expectError(host.get(PROGRAMS + "?status=NONE"), 400, "BAD_REQUEST");
    }

    @Test
    void 제목의_일부로_찾는다() throws Exception {
        App host = host();
        long art = created(host, with(titleOnly(), "title", "Clay Art 100% 체험"));
        created(host, titleOnly());

        assertThat(ids(host, "?title=" + encoded(" clay aRT "))).containsExactly(art);
        assertThat(ids(host, "?title=" + encoded("100%"))).containsExactly(art);
        // 와일드카드로 읽지 않음
        assertThat(ids(host, "?title=" + encoded("Clay%체험"))).isEmpty();
        assertThat(ids(host, "?title=" + encoded(" "))).hasSize(2);
    }

    @Test
    void 수정일_최신순이고_같으면_나중에_만든_것이_먼저다() throws Exception {
        App host = host();
        long first = created(host, titleOnly());
        long second = created(host, titleOnly());
        long third = created(host, titleOnly());
        assertThat(ids(host, "")).containsExactly(third, second, first);

        time.advance(Duration.ofMinutes(1));
        expectOk(update(host, first, with(titleOnly(), "title", "새 제목")));

        assertThat(ids(host, "")).containsExactly(first, third, second);
        assertThat(ids(host, "?sort=updatedAt,asc")).containsExactly(third, second, first);
        expectInvalid(host.get(PROGRAMS + "?sort=type,asc"), "sort");
    }

    @Test
    void 유형과_가격대와_확정_방식으로_거른다() throws Exception {
        App host = host();
        long draft = created(host, titleOnly());
        long course = created(host, with(fullForm(), "price", 180000));
        long cheap = created(host, with(singleForm(ConfirmMode.AUTO), "price", 9999));
        long edge = created(host, with(singleForm(ConfirmMode.AUTO), "price", 10000));
        clearPriceRanges();
        long low = priceRange(0, 10000);
        long high = priceRange(10000, null);

        assertThat(ids(host, "?type=COURSE")).containsExactly(course);
        assertThat(ids(host, "?type=COURSE&type=SINGLE")).containsExactly(edge, cheap, course);
        assertThat(ids(host, "?confirmMode=AUTO")).containsExactly(edge, cheap);
        assertThat(ids(host, "?priceRangeId=" + low)).containsExactly(cheap);
        assertThat(ids(host, "?priceRangeId=" + high)).containsExactly(edge, course);
        assertThat(ids(host, "?priceRangeId=" + low + "&priceRangeId=" + high)).doesNotContain(draft).hasSize(3);
        assertThat(ids(host, "?priceRangeId=" + high + "&type=SINGLE")).containsExactly(edge);
    }

    @Test
    void 제목과_가격과_처리_대기_순으로_정렬한다() throws Exception {
        App host = host();
        long none = created(host, with(titleOnly(), "title", "나무"));
        long high = published(host, with(with(singleForm(ConfirmMode.APPROVAL), "title", "다리"), "price", 50000));
        long low = published(host, with(with(singleForm(ConfirmMode.APPROVAL), "title", "가마"), "price", 10000));
        newMember("guest@example.com");
        requestedBooking("guest@example.com", newSchedule(high, Duration.ofDays(3)), 1);

        assertThat(ids(host, "?sort=title,asc")).containsExactly(low, none, high);
        assertThat(ids(host, "?sort=price,asc")).containsExactly(low, high, none);
        assertThat(ids(host, "?sort=price,desc")).containsExactly(high, low, none);
        assertThat(ids(host, "?sort=pendingBookingCount,desc")).containsExactly(high, low, none);
    }

    @Test
    void 비어_있는_항목은_null이다() throws Exception {
        App host = host();
        created(host, titleOnly());

        JsonNode row = rows(host, "").get(0);

        assertThat(row.propertyNames()).containsExactlyInAnyOrder("id", "title", "coverImageUrl", "type", "status",
                "categoryHidden", "upcomingScheduleCount", "pendingBookingCount",
                "price", "confirmMode", "updatedAt", "version");
        for (String empty : List.of("coverImageUrl", "type", "price", "confirmMode")) {
            assertThat(row.get(empty).isNull()).as(empty).isTrue();
        }
        assertThat(row.get("categoryHidden").asBoolean()).isFalse();
        assertThat(row.get("upcomingScheduleCount").asInt()).isZero();
        assertThat(row.get("updatedAt").asString()).isEqualTo("2027-01-05T12:00:00+09:00");
    }

    @Test
    void 예약_가능한_일정_수와_카테고리_숨김을_보인다() throws Exception {
        App host = host();
        Map<String, Object> form = fullForm();
        long id = published(host, form);
        newSchedule(id, Duration.ofHours(1));
        newSchedule(id, Duration.ofDays(1));
        newSchedule(id, Duration.ofHours(-1), Duration.ofDays(1));
        cancelSchedule(newSchedule(id, Duration.ofDays(1)));
        hideCategory((long) form.get("categoryId"));

        JsonNode row = rows(host, "").get(0);

        assertThat(row.get("upcomingScheduleCount").asInt()).isEqualTo(2);
        assertThat(row.get("categoryHidden").asBoolean()).isTrue();
        assertThat(row.get("price").asInt()).isEqualTo(180000);
        assertThat(row.get("type").asString()).isEqualTo("COURSE");
        assertThat(row.get("confirmMode").asString()).isEqualTo("APPROVAL");
    }

    @Test
    void 쪽을_나누고_행마다_따로_조회하지_않는다() throws Exception {
        App host = host();
        Map<String, Object> form = with(fullForm(), "imageIds", List.of(newImage(), newImage()));
        created(host, form);
        long one = statementsOf(host);
        for (int i = 0; i < 11; i++) {
            newSchedule(created(host, form), Duration.ofDays(1));
        }

        assertThat(statementsOf(host)).isLessThanOrEqualTo(one + 1);
        JsonNode second = expectOk(host.get(PROGRAMS + "?page=2"));
        assertThat(second.get("items")).hasSize(2);
        assertThat(second.get("totalElements").asInt()).isEqualTo(12);
        assertThat(second.get("totalPages").asInt()).isEqualTo(2);
    }

    private long priceRange(int lower, Integer upper) {
        return jdbc.sql("""
                insert into price_range (lower_bound, upper_bound, display_order, version, created_at, updated_at)
                values (?, ?, 1, 0, now(), now()) returning id""").param(lower).param(upper).query(Long.class).single();
    }

    private long statementsOf(App host) throws Exception {
        Statistics statistics = entityManagers.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        try {
            statistics.clear();
            rows(host, "");
            return statistics.getPrepareStatementCount();
        } finally {
            statistics.setStatisticsEnabled(false);
        }
    }

    private JsonNode rows(App host, String query) throws Exception {
        return expectOk(host.get(PROGRAMS + query)).get("items");
    }

    private List<Long> ids(App host, String query) throws Exception {
        return rows(host, query).valueStream().map(row -> row.get("id").asLong()).toList();
    }

    private static String encoded(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
