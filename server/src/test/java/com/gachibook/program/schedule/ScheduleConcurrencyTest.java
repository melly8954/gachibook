package com.gachibook.program.schedule;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.ConcurrentRequests;
import com.gachibook.support.ConcurrentRequests.Sql;
import com.gachibook.support.ProgramApiTestBase;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 일정과 프로그램을 함께 바꾸는 상황 (001 FR-022, 006 research R5, R11) */
class ScheduleConcurrencyTest extends ProgramApiTestBase {

    private static final Duration DAY = Duration.ofDays(1);
    private static final Sql LOCK_PROGRAM = Sql.of("select * from program for update");

    private App host;
    private Map<String, Object> form;
    private long program;

    @BeforeEach
    void program() throws Exception {
        host = host();
        form = with(fullForm(), "bookingCloseHours", 3);
        program = created(host, form);
    }

    @Test
    void 가운데_회차만_바뀌어도_옛_버전으로는_처리할_수_없다() throws Exception {
        long id = newSchedule(program, DAY, DAY.multipliedBy(3), DAY.multipliedBy(9)).getId();
        Map<String, Object> moved = scheduleForm(DAY, DAY.multipliedBy(4), DAY.multipliedBy(9));
        assertThat(expectOk(updateSchedule(host, program, id, moved, 0)).get("version").asLong()).isEqualTo(1);

        expectError(updateSchedule(host, program, id, moved, 0), 409, "CONFLICT_MODIFIED");
        expectError(changeCapacity(host, program, id, 3, 0), 409, "CONFLICT_MODIFIED");
        expectError(cancelSchedule(host, program, id, "사정", 0), 409, "CONFLICT_MODIFIED");
        expectError(deleteSchedule(host, program, id, 0), 409, "CONFLICT_MODIFIED");
        assertThat(count("schedule_session")).isEqualTo(3);
    }

    @Test
    void 유형이_바뀌는_사이의_등록은_바뀐_유형으로_확인한다() throws Exception {
        Sql toSingle = Sql.of("update program set type = 'SINGLE', version = version + 1");

        expectInvalid(ConcurrentRequests.duringUncommitted(dataSource, toSingle,
                () -> createSchedule(host, program, scheduleForm(DAY, DAY.multipliedBy(2)))), "sessions");
        assertThat(count("program_schedule")).isZero();
    }

    @Test
    void 등록하는_사이의_유형과_소요_시간_변경은_새_일정까지_확인한다() throws Exception {
        expectInvalid(ConcurrentRequests.duringUncommitted(dataSource, LOCK_PROGRAM, insertSchedule(),
                () -> update(host, program, with(form, "type", "SINGLE"))), "type");
        expectInvalid(ConcurrentRequests.duringUncommitted(dataSource, LOCK_PROGRAM, insertSchedule(),
                () -> update(host, program, with(form, "durationMinutes", 201))), "durationMinutes");
    }

    @Test
    void 소요_시간이_바뀌는_사이의_등록은_바뀐_값으로_확인한다() throws Exception {
        Sql longer = Sql.of("update program set duration_minutes = 201, version = version + 1");

        expectInvalid(ConcurrentRequests.duringUncommitted(dataSource, longer,
                () -> createSchedule(host, program, scheduleForm(DAY, DAY.plusMinutes(200)))),
                "sessions[1].startAt");
    }

    @Test
    void 등록과_프로그램_삭제가_겹쳐도_주인_없는_일정이_없다() throws Exception {
        expectError(ConcurrentRequests.duringUncommitted(dataSource, LOCK_PROGRAM, insertSchedule(),
                () -> delete(host, program, 0)), 422, "PROGRAM_DELETE_BLOCKED");
        jdbc.sql("delete from program_schedule").update();

        Sql deleted = Sql.of("delete from program_image; delete from program");
        expectError(ConcurrentRequests.duringUncommitted(dataSource, deleted,
                () -> createSchedule(host, program, scheduleForm(DAY, DAY.multipliedBy(2)))), 404, "NOT_FOUND");
        assertThat(count("program_schedule")).isZero();
    }

    @Test
    void 기다리는_사이_첫_회차가_시작되면_취소할_수_없다() throws Exception {
        long id = newSchedule(program, Duration.ofMinutes(1), DAY).getId();

        expectError(ConcurrentRequests.duringUncommitted(dataSource, LOCK_PROGRAM,
                connection -> time.advance(Duration.ofMinutes(1)),
                () -> cancelSchedule(host, program, id, "사정", 0)), 422, "SCHEDULE_ALREADY_STARTED");
    }

    // 회차 간격이 200분인 일정
    private Sql insertSchedule() {
        return Sql.of("""
                with added as (
                    insert into program_schedule (program_id, capacity, first_start_at, last_start_at, version,
                                                  created_at, updated_at)
                    values (%d, 10, '2027-01-06T03:00:00Z', '2027-01-06T06:20:00Z', 0, now(), now()) returning id)
                insert into schedule_session (schedule_id, session_no, start_at)
                select id, 1, timestamptz '2027-01-06T03:00:00Z' from added
                union all select id, 2, timestamptz '2027-01-06T06:20:00Z' from added""".formatted(program));
    }
}
