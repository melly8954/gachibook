package com.gachibook.booking.link;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.program.ConfirmMode;
import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.support.BookingApiTestBase;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 손님의 목록과 상세에 보이는 잔여석 (007 FR-001, 008 integration 2장) */
class RemainingSeatsTest extends BookingApiTestBase {

    private static final String SEARCH = "/api/programs";

    private App host;
    private App guest;
    private long program;
    private ProgramSchedule schedule;

    @BeforeEach
    void data() throws Exception {
        host = host();
        guest = loggedIn(GUEST);
        newMember("b@example.com");
        program = published(host, singleForm(ConfirmMode.APPROVAL));
        schedule = newSchedule(program, DAY.multipliedBy(10));
    }

    @Test
    void 신청과_취소와_거절이_바로_반영된다() throws Exception {
        expectSeats(10, "OPEN");
        long first = expectCreated(request(guest, schedule.getId(), 4)).get("id").asLong();
        expectSeats(6, "OPEN");
        expectOk(reduce(guest, first, 3, 0));
        expectSeats(7, "OPEN");

        long second = requestedBooking("b@example.com", schedule, 7);
        expectSeats(0, "SOLD_OUT");
        assertThat(card("").get("badges").valueStream().map(JsonNode::asString)).containsExactly("SOLD_OUT");
        assertThat(ids("?bookableOnly=true")).isEmpty();

        expectOk(process(host, second, "rejection", "사정"));
        expectSeats(7, "OPEN");
        assertThat(ids("?bookableOnly=true")).containsExactly(program);
        expectOk(cancel(guest, first, Map.of()));
        expectSeats(10, "OPEN");
    }

    @Test
    void 정원이_찬_일정은_가까운_일정순과_카드에서_건너뛴다() throws Exception {
        ProgramSchedule near = newSchedule(program, DAY.multipliedBy(3));
        long other = published(host, singleForm(ConfirmMode.APPROVAL));
        newSchedule(other, DAY.multipliedBy(5));
        assertThat(ids("?sort=schedule,asc")).containsExactly(program, other);

        confirmedBooking("b@example.com", near, 10);

        assertThat(ids("?sort=schedule,asc")).containsExactly(other, program);
        assertThat(ids("?sort=schedule,asc&bookableOnly=true")).containsExactly(other, program);
        JsonNode card = expectOk(get(SEARCH + "?sort=schedule,asc")).get("items").get(1);
        assertThat(card.at("/schedule/firstStartAt").asString()).isEqualTo("2027-01-15T12:00:00+09:00");
        assertThat(card.at("/schedule/remainingSeats").asInt()).isEqualTo(10);

        confirmedBooking("b@example.com", schedule, 10);
        assertThat(ids("?sort=schedule,asc")).containsExactly(other, program);
        assertThat(ids("?bookableOnly=true")).containsExactly(other);
        assertThat(expectOk(get(SEARCH + "?bookableOnly=true")).get("totalElements").asInt()).isEqualTo(1);
    }

    private void expectSeats(int remaining, String status) throws Exception {
        JsonNode shown = expectOk(get(SEARCH + "/" + program)).at("/schedules/0");
        assertThat(shown.get("remainingSeats").asInt()).isEqualTo(remaining);
        assertThat(shown.get("status").asString()).isEqualTo(status);
        JsonNode onCard = card("").get("schedule");
        assertThat(onCard.get("remainingSeats").asInt()).isEqualTo(remaining);
        assertThat(onCard.get("status").asString()).isEqualTo(status);
    }

    private JsonNode card(String query) throws Exception {
        return expectOk(get(SEARCH + query)).get("items").get(0);
    }

    private List<Long> ids(String query) throws Exception {
        return expectOk(get(SEARCH + query)).get("items").valueStream().map(item -> item.get("id").asLong()).toList();
    }
}
