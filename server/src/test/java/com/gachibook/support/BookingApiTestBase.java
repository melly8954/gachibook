package com.gachibook.support;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.booking.core.Booking;
import com.gachibook.booking.core.BookingDeadlines;
import com.gachibook.booking.core.BookingHistoryRepository;
import com.gachibook.booking.core.BookingRepository;
import com.gachibook.program.ConfirmMode;
import com.gachibook.program.schedule.ProgramSchedule;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

/** 예약 테스트의 기반. 예약 테이블은 회원과 함께 비워진다 */
public abstract class BookingApiTestBase extends ProgramApiTestBase {

    protected static final String BOOKINGS = "/api/bookings";
    protected static final String BOOKING_FORM = "/api/booking-form";
    protected static final String HOST_BOOKINGS = "/api/host/bookings";
    protected static final String GUEST = "guest@example.com";
    protected static final int PRICE = 30000;
    protected static final Duration DAY = Duration.ofDays(1);

    @Autowired
    protected BookingRepository bookings;

    @Autowired
    protected BookingHistoryRepository histories;

    private final AtomicInteger numbers = new AtomicInteger();

    /** 가입한 회원의 새 로그인. 시계를 크게 돌리면 전의 로그인은 끝난다 */
    protected App again(String email) throws Exception {
        App app = new App();
        expectOk(login(app, email, PASSWORD));
        return app;
    }

    /** 단회형 프로그램의 내용. 1인당 {@link #PRICE}원, 1회 최대 4명, 마감은 첫 회차 2시간 전 */
    protected Map<String, Object> singleForm(ConfirmMode mode) {
        Map<String, Object> form = fullForm();
        form.put("type", "SINGLE");
        form.put("price", PRICE);
        form.put("confirmMode", mode.name());
        form.put("maxPartySize", 4);
        form.put("bookingCloseHours", 2);
        return form;
    }

    /** 신청을 거치지 않고 바로 저장한 예약. 신청 시각은 지금이다 */
    protected long newBooking(String email, ProgramSchedule schedule, ConfirmMode mode, int people) {
        Instant now = time.instant();
        // 신청이 쓰는 번호와 겹치지 않게 앞 글자를 바꿈
        Booking booking = bookings.save(new Booking("T-000000-%04d".formatted(numbers.incrementAndGet()),
                memberId(email), schedule.getId(), mode, people, PRICE, BookingDeadlines.of(schedule), now));
        histories.save(booking.requested());
        return booking.getId();
    }

    protected long requestedBooking(String email, ProgramSchedule schedule, int people) {
        return newBooking(email, schedule, ConfirmMode.APPROVAL, people);
    }

    protected long confirmedBooking(String email, ProgramSchedule schedule, int people) {
        return newBooking(email, schedule, ConfirmMode.AUTO, people);
    }

    /** 다른 처리를 거쳐야 하는 상태로 바꿈. 바뀐 시각은 지금이다 */
    protected void setBookingStatus(long id, String status) {
        assertThat(jdbc.sql("update booking set status = ?, last_changed_at = ? where id = ?").param(status)
                .param(java.sql.Timestamp.from(time.instant())).param(id).update()).isEqualTo(1);
    }

    protected String bookingStatus(long id) {
        return bookingValue(id, "status", String.class);
    }

    protected <T> T bookingValue(long id, String column, Class<T> type) {
        return jdbc.sql("select " + column + " from booking where id = ?").param(id).query(type).list().getFirst();
    }

    /** 자리를 차지한 인원 */
    protected int takenSeats(long scheduleId) {
        return jdbc.sql("""
                select coalesce(sum(people), 0) from booking
                 where schedule_id = ? and status in ('REQUESTED', 'CONFIRMED')""").param(scheduleId)
                .query(Integer.class).single();
    }

    /** 이력을 {@code 종류 주체 상태 인원 사유 글} 모양으로 차례대로 */
    protected List<String> historyOf(long bookingId) {
        return jdbc.sql("""
                select concat_ws(' ', kind, actor, status, people, reason_code, reason_text) from booking_history
                 where booking_id = ? order by id""").param(bookingId).query(String.class).list();
    }

    protected static Map<String, Object> requestForm(long scheduleId, Object people) {
        Map<String, Object> form = new LinkedHashMap<>();
        form.put("scheduleId", scheduleId);
        form.put("people", people);
        form.put("unitPrice", PRICE);
        return form;
    }

    protected HttpResponse<String> request(Client guest, long scheduleId, Object people) throws Exception {
        return guest.post(BOOKINGS, body(requestForm(scheduleId, people)));
    }

    protected HttpResponse<String> form(Client guest, long scheduleId) throws Exception {
        return guest.get(BOOKING_FORM + "?scheduleId=" + scheduleId);
    }

    protected JsonNode booking(Client guest, long id) throws Exception {
        return expectOk(guest.get(BOOKINGS + "/" + id));
    }

    protected HttpResponse<String> cancel(Client guest, long id, Map<String, ?> reason) throws Exception {
        return guest.post(BOOKINGS + "/" + id + "/cancellation", body(reason));
    }

    protected HttpResponse<String> reduce(Client guest, long id, Object people, long version) throws Exception {
        return guest.put(BOOKINGS + "/" + id + "/people", body(Map.of("people", people, "version", version)));
    }

    protected JsonNode hostBooking(Client host, long id) throws Exception {
        return expectOk(host.get(HOST_BOOKINGS + "/" + id));
    }

    /** 호스트의 처리. {@code action}은 주소의 마지막 부분이다 */
    protected HttpResponse<String> process(Client host, long id, String action) throws Exception {
        return host.post(HOST_BOOKINGS + "/" + id + "/" + action, "{}");
    }

    protected HttpResponse<String> process(Client host, long id, String action, String reason) throws Exception {
        return host.post(HOST_BOOKINGS + "/" + id + "/" + action, body(Map.of("reason", reason)));
    }
}
