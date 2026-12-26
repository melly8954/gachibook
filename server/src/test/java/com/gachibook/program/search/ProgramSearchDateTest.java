package com.gachibook.program.search;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/** 날짜 조건 (007 C-02, research R2) */
class ProgramSearchDateTest extends ProgramSearchTestBase {

    @Test
    void 양_끝_날을_KST로_포함한다() throws Exception {
        App host = host();
        shown(host, fullForm(), until("2027-01-08T23:59:59+09:00"));
        long first = shown(host, fullForm(), until("2027-01-09T00:00:00+09:00"));
        long last = shown(host, fullForm(), until("2027-01-10T23:59:59+09:00"));
        shown(host, fullForm(), until("2027-01-11T00:00:00+09:00"));

        assertThat(ids("?dateFrom=2027-01-09&dateTo=2027-01-10")).containsExactly(first, last);
        assertThat(ids("?dateFrom=2027-01-09")).hasSize(3);
        assertThat(ids("?dateTo=2027-01-10")).hasSize(3);
        assertThat(ids("?dateFrom=2027-01-09&dateTo=2027-01-09")).containsExactly(first);
        assertThat(ids("?dateFrom=2026-01-01&dateTo=2026-01-02")).isEmpty();
        assertThat(ids("?dateFrom=0001-01-01&dateTo=9999-12-31")).hasSize(4);
    }

    @Test
    void 카드와_순서가_기간_안의_일정만_본다() throws Exception {
        App host = host();
        long sooner = shown(host, fullForm(), DAY.multipliedBy(2), DAY.multipliedBy(9), DAY.multipliedBy(10));
        long later = shown(host, fullForm(), DAY.multipliedBy(3), DAY.multipliedBy(8));
        assertThat(ids("")).containsExactly(sooner, later);

        JsonNode page = search("?dateFrom=2027-01-13&dateTo=2027-01-20");

        assertThat(idsOf(page)).containsExactly(later, sooner);
        JsonNode card = page.get("items").get(1);
        assertThat(card.at("/schedule/firstStartAt").asString()).isEqualTo("2027-01-14T12:00:00+09:00");
        assertThat(card.get("otherScheduleCount").asInt()).isEqualTo(1);
    }

    @Test
    void 기간_안의_일정이_모두_마감이면_예약_가능한_것만에서_빠진다() throws Exception {
        long id = shown(host(), fullForm(), HOUR, DAY.multipliedBy(9));

        assertThat(ids("?dateTo=2027-01-05")).containsExactly(id);
        assertThat(ids("?dateTo=2027-01-05&bookableOnly=true")).isEmpty();
        assertThat(ids("?bookableOnly=true")).containsExactly(id);
    }

    @Test
    void 뒤집힌_기간은_거절한다() throws Exception {
        expectInvalid(get(SEARCH + "?dateFrom=2027-01-10&dateTo=2027-01-09"), "dateTo");
    }

    @ParameterizedTest
    @ValueSource(strings = {"dateFrom=2027-13-01", "dateTo=a", "dateFrom=20270109", "dateTo=%2B999999999-12-31"})
    void 날짜로_읽을_수_없는_값은_거절한다(String query) throws Exception {
        expectError(get(SEARCH + "?" + query), 400, "BAD_REQUEST");
    }

    private Duration until(String at) {
        return Duration.between(time.instant(), Instant.parse(at));
    }
}
