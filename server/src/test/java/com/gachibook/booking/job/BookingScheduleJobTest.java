package com.gachibook.booking.job;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.program.ConfirmMode;
import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.support.BookingApiTestBase;
import java.sql.Connection;
import java.sql.Statement;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

/** 자동 거절과 완료 (008 FR-005, FR-008, research R7) */
class BookingScheduleJobTest extends BookingApiTestBase {

    private static final Duration MOMENT = Duration.ofSeconds(1);

    @Autowired
    BookingScheduleJob job;

    private long program;

    @BeforeEach
    void data() throws Exception {
        program = published(host(), singleForm(ConfirmMode.APPROVAL));
        newMember(GUEST);
    }

    @AfterEach
    void removeTrigger() {
        jdbc.sql("drop trigger if exists fail_transition on booking").update();
        jdbc.sql("drop function if exists fail_transition").update();
    }

    @Test
    void 신청_48시간_뒤에_거절하고_자리를_푼다() throws Exception {
        ProgramSchedule schedule = newSchedule(program, DAY.multipliedBy(10));
        long id = requestedBooking(GUEST, schedule, 2);
        time.advance(Duration.ofHours(48).minus(MOMENT));
        job.run();
        assertThat(bookingStatus(id)).isEqualTo("REQUESTED");

        time.advance(MOMENT);
        job.run();
        assertThat(bookingStatus(id)).isEqualTo("REJECTED");
        assertThat(takenSeats(schedule.getId())).isZero();
        assertThat(historyOf(id)).containsExactly("STATUS GUEST REQUESTED 2", "STATUS SYSTEM REJECTED 2 EXPIRED");
        JsonNode reason = booking(again(GUEST), id).get("reason");
        assertThat(reason.get("code").asString()).isEqualTo("EXPIRED");
        assertThat(reason.get("text").isNull()).isTrue();
    }

    @Test
    void 첫_회차가_먼저면_그때_거절한다() {
        long id = requestedBooking(GUEST, newSchedule(program, DAY), 1);
        time.advance(DAY.minus(MOMENT));
        job.run();
        assertThat(bookingStatus(id)).isEqualTo("REQUESTED");
        time.advance(MOMENT);
        job.run();
        assertThat(bookingStatus(id)).isEqualTo("REJECTED");
    }

    @Test
    void 과정형은_마지막_회차가_시작되면_완료된다() {
        long id = confirmedBooking(GUEST, newSchedule(program, DAY, DAY.multipliedBy(8)), 1);
        time.advance(DAY);
        job.run();
        time.advance(DAY.multipliedBy(7).minus(MOMENT));
        job.run();
        assertThat(bookingStatus(id)).isEqualTo("CONFIRMED");

        time.advance(MOMENT);
        job.run();
        job.run();
        assertThat(historyOf(id)).containsExactly("STATUS GUEST CONFIRMED 1", "STATUS SYSTEM COMPLETED 1");
    }

    @Test
    void 실패하거나_잠긴_건은_남기고_다음에_처리한다() throws Exception {
        long failing = requestedBooking(GUEST, newSchedule(program, DAY), 1);
        long locked = requestedBooking(GUEST, newSchedule(program, DAY), 1);
        long normal = requestedBooking(GUEST, newSchedule(program, DAY), 1);
        long completed = confirmedBooking(GUEST, newSchedule(program, DAY), 1);
        jdbc.sql("""
                create function fail_transition() returns trigger language plpgsql as $$
                begin raise exception 'fail'; end $$""").update();
        jdbc.sql("create trigger fail_transition before update on booking for each row when (old.id = " + failing
                + ") execute function fail_transition()").update();
        time.advance(DAY);

        try (Connection other = dataSource.getConnection(); Statement statement = other.createStatement()) {
            other.setAutoCommit(false);
            statement.execute("select * from booking where id = " + locked + " for update");
            job.run();
            other.rollback();
        }
        assertThat(bookingStatus(failing)).isEqualTo("REQUESTED");
        assertThat(historyOf(failing)).hasSize(1);
        assertThat(bookingStatus(locked)).isEqualTo("REQUESTED");
        assertThat(bookingStatus(normal)).isEqualTo("REJECTED");
        assertThat(bookingStatus(completed)).isEqualTo("COMPLETED");

        removeTrigger();
        job.run();
        assertThat(bookingStatus(failing)).isEqualTo("REJECTED");
        assertThat(bookingStatus(locked)).isEqualTo("REJECTED");
    }
}
