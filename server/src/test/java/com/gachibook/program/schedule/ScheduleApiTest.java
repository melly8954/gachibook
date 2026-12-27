package com.gachibook.program.schedule;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.ProgramApiTestBase;
import jakarta.persistence.EntityManagerFactory;
import java.time.Duration;
import java.util.Map;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

/** 일정의 등록, 변경, 취소, 삭제 (006 FR-004, FR-006, FR-007, program-api 2장) */
class ScheduleApiTest extends ProgramApiTestBase {

    private static final Duration DAY = Duration.ofDays(1);

    @Autowired
    EntityManagerFactory entityManagers;

    private App host;
    private long program;

    @BeforeEach
    void program() throws Exception {
        host = host();
        program = published(host, with(fullForm(), "bookingCloseHours", 3));
    }

    @Test
    void 등록하면_손님에게_보이고_취소하면_보이지_않는다() throws Exception {
        assertThat(detail(host, program).get("guestVisibility").asString()).isEqualTo("NO_UPCOMING_SCHEDULE");

        JsonNode created = expectCreated(createSchedule(host, program, scheduleForm(DAY, DAY.plusDays(7))));
        long id = created.get("id").asLong();

        assertThat(created.propertyNames()).containsExactlyInAnyOrder("id", "status", "started", "bookingClosed",
                "sessions", "capacity", "hasActiveBooking", "deletable", "takenSeats", "remainingSeats",
                "pendingBookingCount", "announcementCount", "announceable", "cancelReason", "cancelledAt", "version");
        assertThat(created.get("status").asString()).isEqualTo("UPCOMING");
        assertThat(created.get("sessions").get(1).get("startAt").asString()).isEqualTo("2027-01-13T12:00:00+09:00");
        // 끝 시각은 소요 시간 150분으로 계산
        assertThat(created.get("sessions").get(1).get("endAt").asString()).isEqualTo("2027-01-13T14:30:00+09:00");
        assertThat(created.get("cancelReason").isNull()).isTrue();
        assertThat(created.get("cancelledAt").isNull()).isTrue();
        assertThat(read(id)).isEqualTo(created);
        assertThat(detail(host, program).get("guestVisibility").asString()).isEqualTo("VISIBLE");
        assertThat(detail(host, program).get("hasSchedule").asBoolean()).isTrue();

        JsonNode cancelled = expectOk(cancelSchedule(host, program, id, " 가마가 고장 났어요. ", 0));
        assertThat(cancelled.get("status").asString()).isEqualTo("CANCELLED");
        assertThat(cancelled.get("cancelReason").asString()).isEqualTo("가마가 고장 났어요.");
        assertThat(cancelled.get("cancelledAt").asString()).isEqualTo("2027-01-05T12:00:00+09:00");
        assertThat(cancelled.get("version").asLong()).isEqualTo(1);
        assertThat(detail(host, program).get("guestVisibility").asString()).isEqualTo("NO_UPCOMING_SCHEDULE");
    }

    @Test
    void 회차와_정원을_고친다() throws Exception {
        long id = newSchedule(program, DAY, DAY.multipliedBy(2)).getId();
        Map<String, Object> form = with(scheduleForm(DAY, DAY.multipliedBy(3), DAY.multipliedBy(4)), "capacity", 3);

        JsonNode updated = expectOk(updateSchedule(host, program, id, form, 0));

        assertThat(updated.get("sessions")).hasSize(3);
        assertThat(updated.get("capacity").asInt()).isEqualTo(3);
        assertThat(updated.get("version").asLong()).isEqualTo(1);
        assertThat(read(id)).isEqualTo(updated);
        assertThat(jdbc.sql("select last_start_at = (select max(start_at) from schedule_session) from program_schedule")
                .query(Boolean.class).single()).isTrue();
        expectInvalid(updateSchedule(host, program, id, scheduleForm(DAY), 1), "sessions");
        expectInvalid(host.put(schedulesOf(program) + "/" + id, body(form)), "version");
    }

    @Test
    void 회차가_그대로면_일시의_규칙을_다시_확인하지_않는다() throws Exception {
        long id = newSchedule(program, DAY, DAY.multipliedBy(2)).getId();
        Map<String, Object> same = scheduleForm(DAY, DAY.multipliedBy(2));
        // 회차가 겹친 상태로 만들어 규칙을 확인하면 거절되게 함
        jdbc.sql("update program set duration_minutes = 1440 where id = ?").param(program).update();
        jdbc.sql("update schedule_session set start_at = start_at - interval '1 minute' where session_no = 2").update();
        jdbc.sql("update program_schedule set last_start_at = last_start_at - interval '1 minute'").update();
        Map<String, Object> stored = scheduleForm(DAY, DAY.multipliedBy(2).minusMinutes(1));

        assertThat(expectOk(updateSchedule(host, program, id, with(stored, "capacity", 20), 0))
                .get("capacity").asInt()).isEqualTo(20);
        expectOk(updateSchedule(host, program, id, same, 1));
        expectInvalid(updateSchedule(host, program, id, stored, 2), "sessions[1].startAt");
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 100_000})
    void 정원은_1명부터이고_상한이_없다(int capacity) throws Exception {
        long id = newSchedule(program, DAY, DAY.multipliedBy(2)).getId();

        assertThat(expectOk(changeCapacity(host, program, id, capacity, 0)).get("capacity").asInt())
                .isEqualTo(capacity);
        expectCreated(createSchedule(host, program,
                with(scheduleForm(DAY, DAY.multipliedBy(2)), "capacity", capacity)));
    }

    @Test
    void 잘못된_정원을_거절한다() throws Exception {
        long id = newSchedule(program, DAY, DAY.multipliedBy(2)).getId();
        Map<String, Object> form = scheduleForm(DAY, DAY.multipliedBy(2));

        expectInvalid(createSchedule(host, program, with(form, "capacity", 0)), "capacity");
        expectInvalid(createSchedule(host, program, with(form, "capacity", null)), "capacity");
        expectError(createSchedule(host, program, with(form, "capacity", 2_147_483_648L)), 400, "BAD_REQUEST");
        expectInvalid(updateSchedule(host, program, id, with(form, "capacity", 0), 0), "capacity");
        expectInvalid(changeCapacity(host, program, id, 0, 0), "capacity");
        assertThat(count("program_schedule")).isEqualTo(1);
    }

    @Test
    void 유형이나_소요_시간이_없는_프로그램에는_등록할_수_없다() throws Exception {
        long noType = created(host, with(titleOnly(), "durationMinutes", 60));
        long noDuration = created(host, with(titleOnly(), "type", "SINGLE"));

        expectError(createSchedule(host, noType, scheduleForm(DAY)), 422, "SCHEDULE_PROGRAM_INCOMPLETE");
        expectError(createSchedule(host, noDuration, scheduleForm(DAY)), 422, "SCHEDULE_PROGRAM_INCOMPLETE");
        // 작성 중이어도 둘만 있으면 등록할 수 있음
        long draft = created(host, with(with(titleOnly(), "durationMinutes", 60), "type", "SINGLE"));
        expectCreated(createSchedule(host, draft, scheduleForm(DAY)));
    }

    @Test
    void 첫_회차가_시작되면_고치거나_취소할_수_없다() throws Exception {
        long id = newSchedule(program, Duration.ZERO, DAY).getId();

        expectError(updateSchedule(host, program, id, scheduleForm(DAY, DAY.multipliedBy(2)), 0),
                422, "SCHEDULE_ALREADY_STARTED");
        // 상태를 버전보다 먼저 확인
        expectError(changeCapacity(host, program, id, 20, 99), 422, "SCHEDULE_ALREADY_STARTED");
        expectError(cancelSchedule(host, program, id, "사정", 0), 422, "SCHEDULE_ALREADY_STARTED");
        assertThat(read(id).get("capacity").asInt()).isEqualTo(10);
    }

    @Test
    void 취소한_일정은_다시_처리할_수_없다() throws Exception {
        for (Duration first : new Duration[] {DAY, Duration.ZERO}) {
            ProgramSchedule schedule = newSchedule(program, first, DAY.multipliedBy(2));
            cancelSchedule(schedule);
            long id = schedule.getId();

            for (var response : java.util.List.of(
                    updateSchedule(host, program, id, scheduleForm(DAY, DAY.multipliedBy(2)), 0),
                    changeCapacity(host, program, id, 20, 0), cancelSchedule(host, program, id, "사정", 0))) {
                assertThat(expectError(response, 409, "ALREADY_PROCESSED").get("details").get("currentStatus")
                        .asString()).isEqualTo("CANCELLED");
            }
        }
    }

    @Test
    void 취소_사유는_1자부터_500자까지다() throws Exception {
        long id = newSchedule(program, DAY, DAY.multipliedBy(2)).getId();

        expectInvalid(cancelSchedule(host, program, id, " ", 0), "reason");
        expectInvalid(cancelSchedule(host, program, id, "가".repeat(501), 0), "reason");
        expectInvalid(host.post(schedulesOf(program) + "/" + id + "/cancellation", "{\"version\":0}"), "reason");
        expectOk(cancelSchedule(host, program, id, "가".repeat(500), 0));
    }

    @Test
    void 예정된_일정과_취소된_일정과_끝난_일정을_삭제한다() throws Exception {
        long upcoming = newSchedule(program, DAY, DAY.multipliedBy(2)).getId();
        long ended = newSchedule(program, DAY.negated(), Duration.ZERO).getId();
        ProgramSchedule cancelled = newSchedule(program, DAY, DAY.multipliedBy(2));
        cancelSchedule(cancelled);

        for (long id : new long[] {upcoming, ended, cancelled.getId()}) {
            expectNull(deleteSchedule(host, program, id, 0));
            expectError(host.get(schedulesOf(program) + "/" + id), 404, "NOT_FOUND");
        }
        assertThat(count("schedule_session")).isZero();
        assertThat(detail(host, program).get("hasSchedule").asBoolean()).isFalse();
    }

    @Test
    void 정지_중에는_등록만_할_수_없다() throws Exception {
        long id = newSchedule(program, DAY, DAY.multipliedBy(2)).getId();
        long other = newSchedule(program, DAY, DAY.multipliedBy(2)).getId();
        setHostStatus(EMAIL, "SUSPENDED");
        Map<String, Object> form = scheduleForm(DAY, DAY.multipliedBy(3));

        expectError(createSchedule(host, program, form), 422, "HOST_SUSPENDED");
        expectOk(updateSchedule(host, program, id, form, 0));
        expectOk(changeCapacity(host, program, id, 3, 1));
        expectOk(cancelSchedule(host, program, id, "사정", 2));
        expectNull(deleteSchedule(host, program, other, 0));
    }

    @Test
    void 다른_프로그램의_일정은_404다() throws Exception {
        long id = newSchedule(program, DAY, DAY.multipliedBy(2)).getId();
        long other = created(host, fullForm());

        expectError(host.get(schedulesOf(other) + "/" + id), 404, "NOT_FOUND");
        expectError(updateSchedule(host, other, id, scheduleForm(DAY, DAY.multipliedBy(2)), 0), 404, "NOT_FOUND");
        expectError(changeCapacity(host, other, id, 3, 0), 404, "NOT_FOUND");
        expectError(cancelSchedule(host, other, id, "사정", 0), 404, "NOT_FOUND");
        expectError(deleteSchedule(host, other, id, 0), 404, "NOT_FOUND");
        assertThat(expectOk(host.get(schedulesOf(other))).get("items")).isEmpty();
        assertThat(count("program_schedule")).isEqualTo(1);
    }

    @Test
    void 목록은_행마다_따로_조회하지_않는다() throws Exception {
        newSchedule(program, DAY, DAY.multipliedBy(2));
        long one = statementsOfList();
        for (int i = 0; i < 11; i++) {
            newSchedule(program, DAY, DAY.multipliedBy(2));
        }

        assertThat(statementsOfList()).isLessThanOrEqualTo(one + 1);
        JsonNode second = expectOk(host.get(schedulesOf(program) + "?page=2"));
        assertThat(second.get("items")).hasSize(2);
        assertThat(second.get("items").get(0).get("sessions")).hasSize(2);
        assertThat(second.get("totalElements").asInt()).isEqualTo(12);
        expectInvalid(host.get(schedulesOf(program) + "?page=0&size=7"), "page", "size");
    }

    private long statementsOfList() throws Exception {
        Statistics statistics = entityManagers.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        try {
            statistics.clear();
            expectOk(host.get(schedulesOf(program)));
            return statistics.getPrepareStatementCount();
        } finally {
            statistics.setStatisticsEnabled(false);
        }
    }

    private JsonNode read(long id) throws Exception {
        return expectOk(host.get(schedulesOf(program) + "/" + id));
    }
}
