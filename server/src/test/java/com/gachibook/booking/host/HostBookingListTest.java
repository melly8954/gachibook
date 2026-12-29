package com.gachibook.booking.host;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.program.ConfirmMode;
import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.support.BookingApiTestBase;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 호스트의 예약 목록과 상세 (008 FR-011, FR-012, H-07, H-08, research R11) */
class HostBookingListTest extends BookingApiTestBase {

    private App host;
    private long program;

    @BeforeEach
    void data() throws Exception {
        host = host();
        program = published(host, singleForm(ConfirmMode.APPROVAL));
        member(GUEST, "이손님", "010-9876-5432");
    }

    @Test
    void 행과_상세에는_예약자의_이름과_연락처만_있다() throws Exception {
        long id = requestedBooking(GUEST, newSchedule(program, DAY.multipliedBy(5), DAY.multipliedBy(6)), 2);

        JsonNode row = list("").get("items").get(0);
        assertThat(row.propertyNames()).containsExactlyInAnyOrder("id", "bookingNumber", "programTitle",
                "firstSessionStartAt", "sessionCount", "guestName", "guestPhone", "people", "status", "requestedAt",
                "rejectDueAt", "rejectDueSoon", "confirmable", "availableActions");
        assertThat(row.get("guestName").asString()).isEqualTo("이손님");
        assertThat(row.get("guestPhone").asString()).isEqualTo("01098765432");
        assertThat(row.get("sessionCount").asInt()).isEqualTo(2);

        JsonNode data = hostBooking(host, id);
        assertThat(data.propertyNames()).containsExactlyInAnyOrder("id", "bookingNumber", "status", "people",
                "initialPeople", "unitPrice", "estimatedAmount", "requestedAt", "lastChangedAt", "version", "reason",
                "rejectDueAt", "program", "sessionStartAts", "guestName", "guestPhone", "hostCancelDueAt",
                "noShowDueAt", "noShowWithdrawDueAt", "availableActions");
        assertThat(data.get("program").propertyNames())
                .containsExactlyInAnyOrder("id", "title", "coverImageUrl", "deleted");
        assertThat(data.toString()).doesNotContain(GUEST);
        assertThat(data.get("guestPhone").asString()).isEqualTo("01098765432");
        assertThat(data.get("bookingNumber")).isEqualTo(booking(again(GUEST), id).get("bookingNumber"))
                .isEqualTo(row.get("bookingNumber"));

        // 회원이 고친 값이 바로 보인다 (004 시나리오 2)
        jdbc.sql("update member set name = '박손님', phone = '01011112222' where id = ?").param(memberId(GUEST))
                .update();
        assertThat(hostBooking(host, id).get("guestName").asString()).isEqualTo("박손님");
        assertThat(list("").get("items").get(0).get("guestPhone").asString()).isEqualTo("01011112222");

        jdbc.sql("""
                update member set status = 'DELETED', deleted_at = now(), withdrawn_at = now(),
                       deletion_scheduled_at = now(), email = null, password_hash = null, name = null, phone = null
                 where id = (select member_id from booking)""").update();
        assertThat(hostBooking(host, id).get("guestName").isNull()).isTrue();
        assertThat(list("").get("items").get(0).get("guestPhone").isNull()).isTrue();
    }

    @Test
    void 프로그램과_일정과_상태로_거른다() throws Exception {
        long second = published(host, with(singleForm(ConfirmMode.AUTO), "title", "흙놀이"));
        ProgramSchedule one = newSchedule(program, DAY);
        ProgramSchedule two = newSchedule(program, DAY.multipliedBy(2));
        long a = requestedBooking(GUEST, one, 1);
        long b = confirmedBooking(GUEST, two, 1);
        long c = confirmedBooking(GUEST, newSchedule(second, DAY), 1);

        assertThat(ids("")).containsExactlyInAnyOrder(a, b, c);
        assertThat(ids("?programId=" + program)).containsExactlyInAnyOrder(a, b);
        assertThat(ids("?scheduleId=" + two.getId())).containsExactly(b);
        assertThat(ids("?status=CONFIRMED")).containsExactlyInAnyOrder(b, c);
        assertThat(ids("?status=CONFIRMED&programId=" + second)).containsExactly(c);
        assertThat(ids("?status=CONFIRMED&status=REQUESTED")).containsExactlyInAnyOrder(a, b, c);
        assertThat(ids("?status=REQUESTED&status=REJECTED")).containsExactly(a);
    }

    @Test
    void 기간은_한국_날짜이고_양_끝을_포함한다() throws Exception {
        // 한국 시각 2027-01-06 00:00과 23:59:59, 그 앞뒤
        long before = bookedAt(Duration.ofHours(12).minusSeconds(1));
        long start = bookedAt(Duration.ofHours(12));
        long end = bookedAt(Duration.ofHours(36).minusSeconds(1));
        long after = bookedAt(Duration.ofHours(36));

        assertThat(ids("?dateBasis=FIRST_SESSION&from=2027-01-06&to=2027-01-06"))
                .containsExactlyInAnyOrder(start, end);
        assertThat(ids("?dateBasis=FIRST_SESSION&from=2027-01-07")).containsExactly(after);
        assertThat(ids("?dateBasis=FIRST_SESSION&to=2027-01-05")).containsExactly(before);
        assertThat(ids("?dateBasis=REQUESTED&from=2027-01-05&to=2027-01-05")).hasSize(4);
        assertThat(ids("?dateBasis=REQUESTED&from=2027-01-06")).isEmpty();
        assertThat(ids("?dateBasis=REQUESTED")).hasSize(4);
        expectInvalid(host.get(HOST_BOOKINGS + "?from=2027-01-06"), "dateBasis");
        expectInvalid(host.get(HOST_BOOKINGS + "?to=2027-01-06"), "dateBasis");
    }

    @Test
    void 번호와_이름과_연락처의_일부로_찾는다() throws Exception {
        ProgramSchedule schedule = newSchedule(program, DAY);
        long id = requestedBooking(GUEST, schedule, 1);
        member("b@example.com", "박둘리", "010-5555-1234");
        long other = requestedBooking("b@example.com", schedule, 1);
        String number = bookingValue(id, "booking_number", String.class);

        assertThat(search(number)).containsExactly(id);
        assertThat(search(number.substring(0, 6).toLowerCase())).containsExactlyInAnyOrder(id, other);
        assertThat(search(" 손님 ")).containsExactly(id);
        assertThat(search("010-9876")).containsExactly(id);
        assertThat(search("5555 12")).containsExactly(other);
        assertThat(search("-")).hasSize(2);
        assertThat(search("없음")).isEmpty();
        assertThat(search("%")).isEmpty();
        assertThat(search(" ")).hasSize(2);
    }

    @Test
    void 정렬을_생략하면_신청됨은_첫_회차_순이고_나머지는_신청_최신순이다() throws Exception {
        long far = requestedBooking(GUEST, newSchedule(program, DAY.multipliedBy(3)), 1);
        time.advance(Duration.ofSeconds(1));
        long near = requestedBooking(GUEST, newSchedule(program, DAY), 1);
        time.advance(Duration.ofSeconds(1));
        long middle = requestedBooking(GUEST, newSchedule(program, DAY.multipliedBy(2)), 1);

        assertThat(ids("?status=REQUESTED")).containsExactly(near, middle, far);
        assertThat(ids("")).containsExactly(middle, near, far);
        assertThat(ids("?status=REQUESTED&sort=requestedAt,asc")).containsExactly(far, near, middle);
        assertThat(ids("?sort=firstSessionStartAt,desc")).containsExactly(far, middle, near);
        expectInvalid(host.get(HOST_BOOKINGS + "?sort=people,asc"), "sort");
        JsonNode page = list("?size=10&page=2");
        assertThat(page.get("items")).isEmpty();
        assertThat(page.get("totalElements").asInt()).isEqualTo(3);
    }

    @Test
    void 처리_기한순은_기한이_없는_예약을_맨_뒤에_둔다() throws Exception {
        long late = requestedBooking(GUEST, newSchedule(program, DAY.multipliedBy(5)), 1);
        long confirmed = confirmedBooking(GUEST, newSchedule(program, DAY), 1);
        long soon = requestedBooking(GUEST, newSchedule(program, DAY), 1);

        assertThat(ids("?sort=rejectDueAt,asc")).containsExactly(soon, late, confirmed);
        assertThat(ids("?sort=rejectDueAt,desc")).containsExactly(late, soon, confirmed);
    }

    @Test
    void 행에도_상세와_같은_동작을_준다() throws Exception {
        long id = requestedBooking(GUEST, newSchedule(program, DAY.multipliedBy(5), DAY.multipliedBy(6)), 1);
        for (String status : List.of("REQUESTED", "CONFIRMED", "COMPLETED", "NO_SHOW", "CANCELLED_BY_GUEST")) {
            setBookingStatus(id, status);
            assertThat(list("").get("items").get(0).get("availableActions")).as(status)
                    .isEqualTo(hostBooking(host, id).get("availableActions"));
        }
    }

    @Test
    void 자동_거절이_가까운_신청과_확정할_수_있는_신청을_알린다() throws Exception {
        requestedBooking(GUEST, newSchedule(program, DAY.plusSeconds(1)), 1);
        expectFlags(false, true);
        time.advance(Duration.ofSeconds(1));
        expectFlags(true, true);
        assertThat(pendingCount()).isEqualTo(1);

        time.advance(DAY);
        host = again(EMAIL);
        expectFlags(false, false);
        assertThat(pendingCount()).isEqualTo(1);

        jdbc.sql("update booking set status = 'CONFIRMED'").update();
        expectFlags(false, false);
        assertThat(pendingCount()).isZero();
    }

    @Test
    void 고를_목록에는_예약을_받은_자기_것만_있다() throws Exception {
        long second = published(host, with(singleForm(ConfirmMode.AUTO), "title", "가마 체험"));
        created(host, titleOnly());
        ProgramSchedule early = newSchedule(program, DAY);
        ProgramSchedule late = newSchedule(program, DAY.multipliedBy(5), DAY.multipliedBy(6));
        newSchedule(program, DAY.multipliedBy(3));
        requestedBooking(GUEST, early, 1);
        setBookingStatus(requestedBooking(GUEST, late, 1), "REJECTED");
        confirmedBooking(GUEST, newSchedule(second, DAY), 1);
        cancelSchedule(late);
        jdbc.sql("update program set status = 'PRIVATE', deleted_at = now() where id = ?").param(second).update();
        App other = approvedHost("b@example.com", "나무와손");
        long others = created(other, titleOnly());
        requestedBooking(GUEST, newSchedule(others, DAY), 1);

        JsonNode data = options("");
        assertThat(values(data.get("programs"), "id")).containsExactly(program, second);
        assertThat(data.get("programs").get(1).get("title").asString()).isEqualTo("가마 체험");
        assertThat(data.get("programs").get(1).get("deleted").asBoolean()).isTrue();
        assertThat(data.get("schedules")).isEmpty();

        JsonNode schedulesOf = options("?programId=" + program).get("schedules");
        assertThat(values(schedulesOf, "id")).containsExactly(late.getId(), early.getId());
        assertThat(schedulesOf.get(0).get("cancelled").asBoolean()).isTrue();
        assertThat(schedulesOf.get(0).get("sessionCount").asInt()).isEqualTo(2);
        assertThat(schedulesOf.get(0).get("firstSessionStartAt").asString()).isEqualTo("2027-01-10T12:00:00+09:00");
        assertThat(options("?programId=" + others).get("schedules")).isEmpty();
        // 삭제한 프로그램으로도 거를 수 있다
        assertThat(ids("?programId=" + second)).hasSize(1);
    }

    @Test
    void 다른_호스트의_예약은_보거나_처리할_수_없다() throws Exception {
        long id = requestedBooking(GUEST, newSchedule(program, DAY), 1);
        App other = approvedHost("b@example.com", "나무와손");

        assertThat(expectOk(other.get(HOST_BOOKINGS)).get("items")).isEmpty();
        assertThat(expectOk(other.get(HOST_BOOKINGS + "?programId=" + program)).get("items")).isEmpty();
        assertThat(expectOk(other.get(HOST_BOOKINGS + "/pending-count")).get("count").asInt()).isZero();
        expectError(other.get(HOST_BOOKINGS + "/" + id), 404, "NOT_FOUND");
        expectError(process(other, id, "confirmation"), 404, "NOT_FOUND");
        expectError(process(other, id, "rejection", "사정"), 404, "NOT_FOUND");
        expectError(process(other, id, "cancellation", "사정"), 404, "NOT_FOUND");
        expectError(process(other, id, "no-show"), 404, "NOT_FOUND");
        expectError(process(other, id, "no-show-withdrawal"), 404, "NOT_FOUND");
        expectError(host.get(HOST_BOOKINGS + "/0"), 404, "NOT_FOUND");
        assertThat(historyOf(id)).hasSize(1);
    }

    @Test
    void 상태마다_할_수_있는_동작과_기한을_준다() throws Exception {
        long id = requestedBooking(GUEST, newSchedule(program, DAY.multipliedBy(5), DAY.multipliedBy(6)), 1);
        expectDetail(id, "2027-01-07T12:00:00+09:00", null, null, "CONFIRM", "REJECT", "CANCEL");
        expectOk(process(host, id, "confirmation"));
        expectDetail(id, "2027-01-10T12:00:00+09:00", null, null, "CANCEL");
        setBookingStatus(id, "COMPLETED");
        expectDetail(id, null, "2027-01-14T12:00:00+09:00", null, "MARK_NO_SHOW");
        setBookingStatus(id, "NO_SHOW");
        expectDetail(id, null, null, "2027-01-12T12:00:00+09:00", "WITHDRAW_NO_SHOW");
        setBookingStatus(id, "CANCELLED_BY_GUEST");
        expectDetail(id, null, null, null);
    }

    private void expectDetail(long id, String hostCancel, String noShow, String withdraw, String... actions)
            throws Exception {
        JsonNode data = hostBooking(host, id);
        assertThat(text(data.get("hostCancelDueAt"))).isEqualTo(hostCancel);
        assertThat(text(data.get("noShowDueAt"))).isEqualTo(noShow);
        assertThat(text(data.get("noShowWithdrawDueAt"))).isEqualTo(withdraw);
        assertThat(data.get("availableActions").valueStream().map(JsonNode::asString)).containsExactly(actions);
    }

    private static String text(JsonNode value) {
        return value.isNull() ? null : value.asString();
    }

    private void expectFlags(boolean rejectDueSoon, boolean confirmable) throws Exception {
        JsonNode row = list("").get("items").get(0);
        assertThat(row.get("rejectDueSoon").asBoolean()).isEqualTo(rejectDueSoon);
        assertThat(row.get("confirmable").asBoolean()).isEqualTo(confirmable);
    }

    private int pendingCount() throws Exception {
        return expectOk(host.get(HOST_BOOKINGS + "/pending-count")).get("count").asInt();
    }

    private void member(String email, String name, String phone) {
        newMember(email);
        jdbc.sql("update member set name = ?, phone = ? where email = ?").param(name).param(phone.replace("-", ""))
                .param(email).update();
    }

    private long bookedAt(Duration after) {
        return requestedBooking(GUEST, newSchedule(program, after), 1);
    }

    private JsonNode list(String query) throws Exception {
        return expectOk(host.get(HOST_BOOKINGS + query));
    }

    private JsonNode options(String query) throws Exception {
        return expectOk(host.get(HOST_BOOKINGS + "/filter-options" + query));
    }

    private List<Long> ids(String query) throws Exception {
        return values(list(query).get("items"), "id");
    }

    private List<Long> search(String q) throws Exception {
        return ids("?q=" + URLEncoder.encode(q, StandardCharsets.UTF_8));
    }

    private static List<Long> values(JsonNode items, String field) {
        return items.valueStream().map(item -> item.get(field).asLong()).toList();
    }
}
