package com.gachibook.booking.guest;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.program.ConfirmMode;
import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.support.BookingApiTestBase;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/** 손님의 예약 목록과 상세 (008 FR-011, 005 FR-005, research R12) */
class MyBookingApiTest extends BookingApiTestBase {

    private App guest;
    private long program;

    @BeforeEach
    void data() throws Exception {
        program = published(host(), singleForm(ConfirmMode.APPROVAL));
        guest = loggedIn(GUEST);
    }

    @Test
    void 예정은_첫_회차가_가까운_순으로_이어진다() throws Exception {
        List<Long> expected = new ArrayList<>();
        // 세 건씩 첫 회차 시각이 같음
        for (int i = 0; i < 15; i++) {
            ProgramSchedule schedule = newSchedule(program, DAY.multipliedBy(3 + i / 3));
            expected.add(i % 2 == 0 ? requestedBooking(GUEST, schedule, 1) : confirmedBooking(GUEST, schedule, 1));
        }
        closed(DAY);

        JsonNode first = list("UPCOMING", null);
        assertThat(first.get("items")).hasSize(10);
        assertThat(first.get("totalElements").asInt()).isEqualTo(15);
        // 이어 부르는 사이 앞쪽에 새 예약이 생김
        confirmedBooking(GUEST, newSchedule(program, DAY), 1);
        JsonNode second = list("UPCOMING", first.get("nextCursor").asString());
        assertThat(second.get("nextCursor").isNull()).isTrue();
        assertThat(second.get("totalElements").isNull()).isTrue();

        List<Long> ids = new ArrayList<>(ids(first));
        ids.addAll(ids(second));
        assertThat(ids).isEqualTo(expected);
        assertThat(ids(expectOk(guest.get(BOOKINGS)))).hasSize(10);
    }

    @Test
    void 지난_예약은_마지막_회차가_최근인_순이다() throws Exception {
        List<Long> expected = new ArrayList<>();
        for (int i = 0; i < 15; i++) {
            long id = confirmedBooking(GUEST, newSchedule(program, DAY, DAY.multipliedBy(2 + i / 3)), 1);
            setBookingStatus(id, i % 2 == 0 ? "COMPLETED" : "NO_SHOW");
            expected.addFirst(id);
        }
        requestedBooking(GUEST, newSchedule(program, DAY), 1);

        assertThat(all("PAST")).isEqualTo(expected);
    }

    @Test
    void 취소와_거절은_마지막에_바뀐_순이다() throws Exception {
        List<Long> expected = new ArrayList<>();
        String[] statuses = {"REJECTED", "CANCELLED_BY_GUEST", "CANCELLED_BY_HOST"};
        for (int i = 0; i < 15; i++) {
            long id = requestedBooking(GUEST, newSchedule(program, DAY.multipliedBy(20 - i)), 1);
            if (i % 3 == 0) {
                time.advance(Duration.ofSeconds(1));
            }
            setBookingStatus(id, statuses[i % 3]);
            expected.addFirst(id);
        }

        assertThat(all("CLOSED")).isEqualTo(expected);
    }

    @Test
    void 목록의_행에는_예약과_프로그램의_요약이_있다() throws Exception {
        long id = confirmedBooking(GUEST, newSchedule(program, DAY, DAY.multipliedBy(2)), 3);
        newMember("b@example.com");
        confirmedBooking("b@example.com", newSchedule(program, DAY), 1);

        JsonNode items = list("UPCOMING", null).get("items");
        assertThat(items).hasSize(1);
        JsonNode row = items.get(0);
        assertThat(row.propertyNames()).containsExactlyInAnyOrder("id", "bookingNumber", "status", "programTitle",
                "coverImageUrl", "programDeleted", "firstSessionStartAt", "sessionCount", "people");
        assertThat(row.get("id").asLong()).isEqualTo(id);
        assertThat(row.get("firstSessionStartAt").asString()).isEqualTo("2027-01-06T12:00:00+09:00");
        assertThat(row.get("sessionCount").asInt()).isEqualTo(2);
        assertThat(row.get("people").asInt()).isEqualTo(3);
        assertThat(row.get("coverImageUrl").asString()).startsWith("http");
        assertThat(row.get("programDeleted").asBoolean()).isFalse();
    }

    @Test
    void 잘못된_조건은_거절한다() throws Exception {
        for (int i = 0; i < 11; i++) {
            confirmedBooking(GUEST, newSchedule(program, DAY), 1);
        }
        String cursor = list("UPCOMING", null).get("nextCursor").asString();
        expectError(guest.get(BOOKINGS + "?tab=PAST&cursor=" + cursor), 400, "BAD_REQUEST");
        expectError(guest.get(BOOKINGS + "?cursor=abc"), 400, "BAD_REQUEST");
        assertThat(guest.get(BOOKINGS + "?tab=NONE").statusCode()).isEqualTo(400);
    }

    @Test
    void 상세의_항목() throws Exception {
        long id = requestedBooking(GUEST, newSchedule(program, DAY.multipliedBy(10)), 2);

        JsonNode data = booking(guest, id);
        assertThat(data.propertyNames()).containsExactlyInAnyOrder("id", "bookingNumber", "status", "people",
                "unitPrice", "estimatedAmount", "requestedAt", "version", "reason", "rejectDueAt", "guestCancelDueAt",
                "program", "sessionStartAts", "roadAddress", "detailAddress", "host", "announcements",
                "availableActions");
        assertThat(data.get("program").propertyNames())
                .containsExactlyInAnyOrder("id", "title", "coverImageUrl", "deleted", "materials");
        assertThat(data.get("program").get("materials").asString()).isEqualTo("앞치마");
        assertThat(data.get("program").get("deleted").asBoolean()).isFalse();
        assertThat(data.get("roadAddress").asString()).isEqualTo(ADDRESS);
        assertThat(data.get("requestedAt").asString()).isEqualTo("2027-01-05T12:00:00+09:00");
        assertThat(data.get("rejectDueAt").asString()).isEqualTo("2027-01-07T12:00:00+09:00");
        assertThat(data.get("guestCancelDueAt").asString()).isEqualTo("2027-01-07T12:00:00+09:00");
        assertThat(data.get("reason").isNull()).isTrue();
        assertThat(data.get("host").propertyNames())
                .containsExactlyInAnyOrder("activityName", "profileImageUrl", "phone");
        assertThat(data.get("host").get("activityName").asString()).isEqualTo("흙과손");
        assertThat(data.get("host").get("profileImageUrl").isNull()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"REQUESTED", "CONFIRMED", "REJECTED", "CANCELLED_BY_GUEST", "CANCELLED_BY_HOST",
            "COMPLETED", "NO_SHOW"})
    void 상태마다_보이는_것이_다르다(String status) throws Exception {
        long id = requestedBooking(GUEST, newSchedule(program, DAY.multipliedBy(10)), 2);
        setBookingStatus(id, status);

        JsonNode data = booking(guest, id);
        assertThat(data.get("host").get("activityName").asString()).isEqualTo("흙과손");
        if (status.equals("CONFIRMED")) {
            assertThat(data.get("host").get("phone").asString()).isEqualTo("021234567");
        } else {
            assertThat(data.get("host").get("phone").isNull()).isTrue();
        }
        assertThat(data.get("rejectDueAt").isNull()).isEqualTo(!status.equals("REQUESTED"));
        boolean active = status.equals("REQUESTED") || status.equals("CONFIRMED");
        assertThat(data.get("guestCancelDueAt").isNull()).isEqualTo(!active);
        assertThat(actions(data)).isEqualTo(active ? List.of("CANCEL", "REDUCE_PEOPLE") : List.of());
    }

    @Test
    void 할_수_있는_동작은_인원과_기한에_따라_다르다() throws Exception {
        long alone = confirmedBooking(GUEST, newSchedule(program, DAY.plusSeconds(1)), 1);
        assertThat(actions(booking(guest, alone))).containsExactly("CANCEL");
        time.advance(Duration.ofSeconds(1));
        assertThat(actions(booking(guest, alone))).isEmpty();
    }

    @Test
    void 삭제한_프로그램의_예약도_볼_수_있다() throws Exception {
        long id = confirmedBooking(GUEST, newSchedule(program, DAY), 1);
        jdbc.sql("update program set status = 'PRIVATE', deleted_at = now() where id = ?").param(program).update();

        assertThat(booking(guest, id).get("program").get("deleted").asBoolean()).isTrue();
        assertThat(list("UPCOMING", null).get("items").get(0).get("programDeleted").asBoolean()).isTrue();
    }

    @Test
    void 비워진_내용은_null이다() throws Exception {
        long id = confirmedBooking(GUEST, newSchedule(program, DAY), 1);
        setBookingStatus(id, "COMPLETED");
        jdbc.sql("delete from program_image where program_id = ?").param(program).update();
        jdbc.sql("""
                update program set status = 'PRIVATE', deleted_at = now(), materials = null, detail_address = null,
                       road_address = null, zip_code = null, region_code = null, sido = null, sigungu = null
                 where id = ?""").param(program).update();

        JsonNode data = booking(guest, id);
        assertThat(data.get("program").get("coverImageUrl").isNull()).isTrue();
        assertThat(data.get("program").get("materials").isNull()).isTrue();
        assertThat(data.get("roadAddress").isNull()).isTrue();
        assertThat(data.get("detailAddress").isNull()).isTrue();
        assertThat(list("PAST", null).get("items").get(0).get("coverImageUrl").isNull()).isTrue();
    }

    @Test
    void 남의_예약과_없는_예약은_404다() throws Exception {
        long id = confirmedBooking(GUEST, newSchedule(program, DAY), 1);
        App other = loggedIn("b@example.com");
        expectError(other.get(BOOKINGS + "/" + id), 404, "NOT_FOUND");
        expectError(guest.get(BOOKINGS + "/0"), 404, "NOT_FOUND");
    }

    private void closed(Duration after) {
        setBookingStatus(requestedBooking(GUEST, newSchedule(program, after), 1), "REJECTED");
    }

    private JsonNode list(String tab, String cursor) throws Exception {
        return expectOk(guest.get(BOOKINGS + "?tab=" + tab + (cursor == null ? "" : "&cursor=" + cursor)));
    }

    private List<Long> all(String tab) throws Exception {
        JsonNode first = list(tab, null);
        assertThat(first.get("items")).hasSize(10);
        List<Long> ids = new ArrayList<>(ids(first));
        ids.addAll(ids(list(tab, first.get("nextCursor").asString())));
        return ids;
    }

    private static List<Long> ids(JsonNode page) {
        return page.get("items").valueStream().map(item -> item.get("id").asLong()).toList();
    }

    private static List<String> actions(JsonNode data) {
        return data.get("availableActions").valueStream().map(JsonNode::asString).toList();
    }
}
