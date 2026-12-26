package com.gachibook.booking.host;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.program.ConfirmMode;
import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.support.BookingApiTestBase;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.stream.LongStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 여러 건 확정 (008 FR-004, research R11) */
class BookingBulkConfirmTest extends BookingApiTestBase {

    private App host;
    private ProgramSchedule schedule;

    @BeforeEach
    void data() throws Exception {
        host = host();
        schedule = newSchedule(published(host, singleForm(ConfirmMode.APPROVAL)), DAY.multipliedBy(10));
    }

    @AfterEach
    void removeTrigger() {
        jdbc.sql("drop trigger if exists fail_confirm on booking").update();
        jdbc.sql("drop function if exists fail_confirm").update();
    }

    @Test
    void 처리할_수_없는_건은_빼고_확정한다() throws Exception {
        long first = requested("a1@example.com");
        long second = requested("a2@example.com");
        long third = requested("a3@example.com");
        long cancelled = requested("a4@example.com");
        setBookingStatus(cancelled, "CANCELLED_BY_GUEST");
        App other = approvedHost("b@example.com", "나무와손");
        long othersProgram = created(other, titleOnly());
        long others = requestedBooking("a1@example.com", newSchedule(othersProgram, DAY), 1);

        JsonNode data = expectOk(confirmAll(List.of(third, first, second, first, cancelled, others, 0L)));
        assertThat(data.get("confirmedCount").asInt()).isEqualTo(3);
        assertThat(data.get("skippedCount").asInt()).isEqualTo(3);
        assertThat(List.of(bookingStatus(first), bookingStatus(second), bookingStatus(third)))
                .containsOnly("CONFIRMED");
        assertThat(bookingStatus(cancelled)).isEqualTo("CANCELLED_BY_GUEST");
        assertThat(bookingStatus(others)).isEqualTo("REQUESTED");
        assertThat(historyOf(first)).hasSize(2);
    }

    @Test
    void 한_건이_실패해도_나머지는_확정된다() throws Exception {
        long failing = requested("a1@example.com");
        long next = requested("a2@example.com");
        jdbc.sql("""
                create function fail_confirm() returns trigger language plpgsql as $$
                begin raise exception 'fail'; end $$""").update();
        jdbc.sql("create trigger fail_confirm before update on booking for each row when (old.id = " + failing
                + ") execute function fail_confirm()").update();

        JsonNode data = expectOk(confirmAll(List.of(failing, next)));
        assertThat(data.get("confirmedCount").asInt()).isEqualTo(1);
        assertThat(data.get("skippedCount").asInt()).isEqualTo(1);
        assertThat(bookingStatus(failing)).isEqualTo("REQUESTED");
        assertThat(historyOf(failing)).hasSize(1);
        assertThat(bookingStatus(next)).isEqualTo("CONFIRMED");
    }

    @Test
    void 한_번에_쉰_건까지_받는다() throws Exception {
        expectInvalid(confirmAll(List.of()), "bookingIds");
        expectInvalid(host.post(HOST_BOOKINGS + "/confirmations", "{}"), "bookingIds");
        expectInvalid(confirmAll(LongStream.rangeClosed(1, 51).boxed().toList()), "bookingIds");
        assertThat(expectOk(confirmAll(LongStream.rangeClosed(1_000_001, 1_000_050).boxed().toList()))
                .get("skippedCount").asInt()).isEqualTo(50);
    }

    private long requested(String email) {
        newMember(email);
        return requestedBooking(email, schedule, 1);
    }

    private HttpResponse<String> confirmAll(List<Long> ids) throws Exception {
        return host.post(HOST_BOOKINGS + "/confirmations", body(Map.of("bookingIds", ids)));
    }
}
