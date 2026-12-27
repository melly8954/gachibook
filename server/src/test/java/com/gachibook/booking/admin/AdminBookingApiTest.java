package com.gachibook.booking.admin;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.program.ConfirmMode;
import com.gachibook.support.BookingApiTestBase;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;

/** 운영자의 예약 조회 (011 FR-001, FR-004, A-12, A-13, SC-001) */
class AdminBookingApiTest extends BookingApiTestBase {

    private static final String ADMIN_BOOKINGS = "/api/admin/bookings";
    private static final String OTHER = "b@example.com";

    private App host;
    private Staff staff;
    private long program;

    @BeforeEach
    void data() throws Exception {
        host = host();
        staff = staff(Role.OPERATIONS);
        program = published(host, singleForm(ConfirmMode.APPROVAL));
        member(GUEST, "이손님", "01098765432");
        member(OTHER, "박바다", "0111234567");
    }

    /** 신청 순서대로 "T-000000-0001", "…0002"인 예약. 두 번째는 다른 호스트의 것이다 */
    private void two() throws Exception {
        requestedBooking(GUEST, newSchedule(program, DAY.multipliedBy(5), DAY.multipliedBy(6)), 2);
        time.advance(DAY);
        host = again(EMAIL);
        staff = staff(Role.OPERATIONS);
        App other = approvedHost("c@example.com", "나무 공방");
        Map<String, Object> form = with(singleForm(ConfirmMode.AUTO), "title", "Wood 놀이");
        form.put("imageIds", List.of(newImage(memberId("c@example.com"), "PROGRAM")));
        long second = published(other, form);
        confirmedBooking(OTHER, newSchedule(second, DAY.multipliedBy(2)), 1);
    }

    @Test
    void 여러_호스트의_예약이_신청_최신순이고_연락처는_가려져_있다() throws Exception {
        two();

        JsonNode page = list("");

        assertThat(page.get("items").valueStream().map(row -> row.get("guestName").asString() + " "
                + row.get("maskedGuestPhone").asString() + " " + row.get("hostActivityName").asString() + " "
                + row.get("programTitle").asString() + " " + row.get("status").asString()))
                .containsExactly("박바다 011-****-4567 나무 공방 Wood 놀이 CONFIRMED",
                        "이손님 010-****-5432 흙과손 4주 도자기 정규반 REQUESTED");
        JsonNode row = page.at("/items/1");
        assertThat(row.propertyNames()).containsExactlyInAnyOrder("id", "bookingNumber", "programTitle",
                "programDeleted", "hostActivityName", "firstSessionStartAt", "sessionCount", "guestName",
                "maskedGuestPhone", "people", "status", "requestedAt");
        assertThat(row.get("sessionCount").asInt()).isEqualTo(2);
        assertThat(row.get("people").asInt()).isEqualTo(2);
        assertThat(row.get("programDeleted").asBoolean()).isFalse();
        assertThat(row.get("firstSessionStartAt").asString()).isEqualTo("2027-01-10T12:00:00+09:00");
        assertThat(row.get("requestedAt").asString()).isEqualTo("2027-01-05T12:00:00+09:00");
        assertThat(page.toString()).doesNotContain("01098765432", "0111234567", GUEST, OTHER);
    }

    // 첫 예약은 1월 5일 신청, 1월 10일 시작이고 두 번째는 1월 6일 신청, 1월 8일 시작
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "activityName=나무공방                                       | 박바다",
            "programTitle=wood                                           | 박바다",
            "programTitle=도자기                                         | 이손님",
            "status=REQUESTED                                            | 이손님",
            "bookingNumber=t-0                                           | 박바다,이손님",
            "bookingNumber=없는번호                                      | ''",
            "guestName=바다                                              | 박바다",
            "guestName=바다&status=REQUESTED                             | ''",
            "guestPhone=010-9876                                         | 이손님",
            "guestPhone=1234                                             | 박바다",
            "guestPhone=-                                                | ''",
            "guestPhone=이손님                                           | ''",
            "guestName=01098765432                                       | ''",
            "dateBasis=REQUESTED&from=2027-01-05&to=2027-01-05           | 이손님",
            "dateBasis=REQUESTED&from=2027-01-06                         | 박바다",
            "dateBasis=FIRST_SESSION&from=2027-01-10&to=2027-01-10       | 이손님",
            "dateBasis=FIRST_SESSION&to=2027-01-08                       | 박바다",
            "dateBasis=FIRST_SESSION                                     | 박바다,이손님",
            "sort=requestedAt,asc                                        | 이손님,박바다",
            "sort=firstSessionStartAt,asc                                | 박바다,이손님",
            "sort=firstSessionStartAt,desc                               | 이손님,박바다"})
    void 조건에_맞는_예약만_보인다(String query, String expected) throws Exception {
        two();

        JsonNode page = list("?" + encoded(query));

        List<String> names = expected.isEmpty() ? List.of() : List.of(expected.split(","));
        assertThat(page.get("items").valueStream().map(row -> row.get("guestName").asString()))
                .containsExactlyElementsOf(names);
        assertThat(page.get("totalElements").asInt()).isEqualTo(names.size());
    }

    @Test
    void 기준_없는_기간과_쓸_수_없는_정렬은_거절한다() throws Exception {
        expectInvalid(staff.get(ADMIN_BOOKINGS + "?from=2027-01-05"), "dateBasis");
        expectInvalid(staff.get(ADMIN_BOOKINGS + "?to=2027-01-05"), "dateBasis");
        expectInvalid(staff.get(ADMIN_BOOKINGS + "?sort=guestName,asc"), "sort");
    }

    @Test
    void 상세에는_원본과_이력이_최신순으로_보인다() throws Exception {
        long id = requestedBooking(GUEST, newSchedule(program, DAY.multipliedBy(5), DAY.multipliedBy(6)), 3);
        assertThat(booking(id).get("rejectDueAt").asString()).isEqualTo("2027-01-07T12:00:00+09:00");
        assertThat(booking(id).get("reason").isNull()).isTrue();
        time.advance(Duration.ofMinutes(1));
        expectOk(process(host, id, "confirmation"));
        App guest = again(GUEST);
        expectOk(reduce(guest, id, 2, bookingValue(id, "version", Long.class)));
        time.advance(Duration.ofMinutes(1));
        expectOk(cancel(guest, id, Map.of("reasonCode", "OTHER", "reasonText", "이사해요")));

        JsonNode found = booking(id);

        assertThat(found.propertyNames()).containsExactlyInAnyOrder("id", "bookingNumber", "status", "people",
                "initialPeople", "unitPrice", "estimatedAmount", "requestedAt", "lastChangedAt", "rejectDueAt",
                "reason", "program", "sessionStartAts", "host", "guest", "histories");
        assertThat(found.get("status").asString()).isEqualTo("CANCELLED_BY_GUEST");
        assertThat(found.get("people").asInt()).isEqualTo(2);
        assertThat(found.get("initialPeople").asInt()).isEqualTo(3);
        assertThat(found.get("estimatedAmount").asLong()).isEqualTo(2L * PRICE);
        assertThat(found.get("rejectDueAt").isNull()).isTrue();
        assertThat(found.at("/reason/code").asString()).isEqualTo("OTHER");
        assertThat(found.at("/reason/text").asString()).isEqualTo("이사해요");
        assertThat(found.get("sessionStartAts")).hasSize(2);
        assertThat(found.get("program").propertyNames())
                .containsExactlyInAnyOrder("id", "title", "coverImageUrl", "deleted");
        assertThat(found.at("/program/id").asLong()).isEqualTo(program);
        assertThat(found.at("/host/memberId").asLong()).isEqualTo(memberId(EMAIL));
        assertThat(found.at("/host/activityName").asString()).isEqualTo("흙과손");
        assertThat(found.at("/guest/memberId").asLong()).isEqualTo(memberId(GUEST));
        assertThat(found.at("/guest/name").asString()).isEqualTo("이손님");
        assertThat(found.at("/guest/email").asString()).isEqualTo(GUEST);
        assertThat(found.at("/guest/phone").asString()).isEqualTo("01098765432");
        assertThat(histories(found)).containsExactly(
                "2027-01-05T12:02:00+09:00 STATUS GUEST CANCELLED_BY_GUEST 2 OTHER/이사해요",
                "2027-01-05T12:01:00+09:00 PEOPLE GUEST CONFIRMED 2 null",
                "2027-01-05T12:01:00+09:00 STATUS HOST CONFIRMED 3 null",
                "2027-01-05T12:00:00+09:00 STATUS GUEST REQUESTED 3 null");

        expectError(staff.get(ADMIN_BOOKINGS + "/0"), 404, "NOT_FOUND");
    }

    @Test
    void 지워진_사유는_비어_있고_삭제한_프로그램의_예약도_열린다() throws Exception {
        long id = requestedBooking(GUEST, newSchedule(program, DAY.multipliedBy(5)), 1);
        expectOk(process(host, id, "rejection", "사정"));
        jdbc.sql("update booking_history set reason_text = null").update();
        expectOk(unpublish(host, program));
        expectNull(delete(host, program));

        JsonNode found = booking(id);

        assertThat(found.get("reason").isNull()).isTrue();
        assertThat(found.at("/histories/0/reason").isNull()).isTrue();
        assertThat(found.at("/program/deleted").asBoolean()).isTrue();
        assertThat(list("").at("/items/0/programDeleted").asBoolean()).isTrue();
    }

    // 011 research R5: 삭제 예정 시각이 지났으면 지워지기 전이어도 탈퇴한 회원
    @ParameterizedTest
    @CsvSource({"true", "false"})
    void 탈퇴한_회원은_보이지_않고_찾아지지_않는다(boolean erased) throws Exception {
        long id = requestedBooking(GUEST, newSchedule(program, DAY.multipliedBy(5)), 1);
        for (String email : List.of(GUEST, EMAIL)) {
            long memberId = memberId(email);
            if (erased) {
                erase(memberId);
            } else {
                jdbc.sql("""
                        update member set status = 'WITHDRAWING', withdrawn_at = ?::timestamptz,
                               deletion_scheduled_at = ?::timestamptz where id = ?""")
                        .params("2026-12-29T12:00:00+09:00", "2027-01-05T12:00:00+09:00", memberId).update();
            }
        }

        JsonNode found = booking(id);
        assertThat(found.get("host").isNull()).isTrue();
        assertThat(found.get("guest").isNull()).isTrue();
        JsonNode row = list("").at("/items/0");
        for (String field : List.of("hostActivityName", "guestName", "maskedGuestPhone")) {
            assertThat(row.get(field).isNull()).as(field).isTrue();
        }
        for (String query : List.of("guestName=이손님", "guestPhone=01098765432", "activityName=흙과손")) {
            assertThat(list("?" + encoded(query)).get("items")).as(query).isEmpty();
        }
    }

    private static List<String> histories(JsonNode booking) {
        return booking.get("histories").valueStream().map(row -> {
            JsonNode reason = row.get("reason");
            return String.join(" ", row.get("createdAt").asString(), row.get("kind").asString(),
                    row.get("actor").asString(), row.get("status").asString(), row.get("people").asString(),
                    reason.isNull() ? "null" : reason.get("code").asString() + "/" + reason.get("text").asString());
        }).toList();
    }

    private JsonNode list(String query) throws Exception {
        return expectOk(staff.get(ADMIN_BOOKINGS + query));
    }

    private JsonNode booking(long id) throws Exception {
        return expectOk(staff.get(ADMIN_BOOKINGS + "/" + id));
    }

    private void member(String email, String name, String phone) {
        jdbc.sql("update member set name = ?, phone = ? where id = ?")
                .params(name, phone, newMember(email).getId()).update();
    }

    // 한글처럼 ASCII가 아닌 글자만 인코딩하고 나머지는 적은 그대로 보냄
    private static String encoded(String query) {
        StringBuilder encoded = new StringBuilder();
        query.chars().forEach(c -> encoded.append(c < 128 ? String.valueOf((char) c)
                : URLEncoder.encode(String.valueOf((char) c), StandardCharsets.UTF_8)));
        return encoded.toString();
    }
}
