package com.gachibook.program.schedule;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.ProgramApiTestBase;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 일정의 상태와 탭 (006 H-05, FR-012, research R5). 예약 마감은 24시간 전이다 */
class ScheduleStatusTest extends ProgramApiTestBase {

    private static final Duration HOUR = Duration.ofHours(1);
    private static final Duration SECOND = Duration.ofSeconds(1);

    private App host;
    private Map<String, Object> form;
    private long program;

    @BeforeEach
    void program() throws Exception {
        host = host();
        form = fullForm();
        program = created(host, form);
    }

    @Test
    void 정각부터_마감하고_시작하고_끝난다() throws Exception {
        Duration close = Duration.ofHours(24);
        Duration later = Duration.ofDays(9);

        expectState("UPCOMING", false, false, close.plus(SECOND), later);
        expectState("UPCOMING", false, true, close, later);
        expectState("UPCOMING", false, true, SECOND, later);
        expectState("UPCOMING", true, true, Duration.ZERO, later);
        expectState("UPCOMING", true, true, later.negated(), SECOND);
        expectState("ENDED", true, false, later.negated(), Duration.ZERO);
    }

    @Test
    void 취소된_일정은_시작했는지만_시각으로_정한다() throws Exception {
        for (Duration first : List.of(HOUR, HOUR.negated())) {
            ProgramSchedule schedule = newSchedule(program, first, HOUR.multipliedBy(9));
            cancelSchedule(schedule);

            JsonNode found = expectOk(host.get(schedulesOf(program) + "/" + schedule.getId()));
            assertThat(found.get("status").asString()).isEqualTo("CANCELLED");
            assertThat(found.get("started").asBoolean()).isEqualTo(first.isNegative());
            assertThat(found.get("bookingClosed").asBoolean()).isFalse();
        }
    }

    @Test
    void 탭마다_정렬이_다르다() throws Exception {
        long far = add(HOUR.multipliedBy(5), HOUR.multipliedBy(50));
        long near = add(HOUR, HOUR.multipliedBy(90));
        // 진행 중인 과정형은 마지막 회차까지 예정 탭
        long running = add(HOUR.multipliedBy(-3), HOUR);
        long nearToo = add(HOUR, HOUR.multipliedBy(10));
        long older = add(HOUR.multipliedBy(-9), HOUR.multipliedBy(-5));
        long newer = add(HOUR.multipliedBy(-90), HOUR.multipliedBy(-1));
        long cancelledFirst = cancelled(HOUR.multipliedBy(2));
        long cancelledLast = cancelled(HOUR);

        assertThat(ids("")).containsExactly(running, near, nearToo, far);
        assertThat(ids("?tab=UPCOMING")).isEqualTo(ids(""));
        assertThat(ids("?tab=PAST")).containsExactly(newer, older);
        assertThat(ids("?tab=CANCELLED")).containsExactly(cancelledLast, cancelledFirst);
        expectError(host.get(schedulesOf(program) + "?tab=NONE"), 400, "BAD_REQUEST");
    }

    @Test
    void 예약_마감을_바꾸면_예정_일정에_바로_적용된다() throws Exception {
        long id = add(Duration.ofHours(20), Duration.ofDays(5));
        assertThat(closed(id)).isTrue();

        expectOk(update(host, program, with(form, "bookingCloseHours", 3)));
        assertThat(closed(id)).isFalse();

        // 작성 중에는 마감을 비울 수 있고, 그동안은 시작할 때 마감
        expectOk(update(host, program, with(form, "bookingCloseHours", null)));
        assertThat(closed(id)).isFalse();
    }

    private void expectState(String status, boolean started, boolean closed, Duration... after) throws Exception {
        JsonNode found = expectOk(host.get(schedulesOf(program) + "/" + add(after)));
        assertThat(found.get("status").asString()).isEqualTo(status);
        assertThat(found.get("started").asBoolean()).isEqualTo(started);
        assertThat(found.get("bookingClosed").asBoolean()).isEqualTo(closed);
    }

    private boolean closed(long id) throws Exception {
        return expectOk(host.get(schedulesOf(program) + "/" + id)).get("bookingClosed").asBoolean();
    }

    private long add(Duration... after) {
        return newSchedule(program, after).getId();
    }

    /** ago만큼 전에 취소한 일정 */
    private long cancelled(Duration ago) {
        long id = add(HOUR, HOUR.multipliedBy(9));
        Instant at = time.instant().minus(ago);
        jdbc.sql("update program_schedule set cancelled_at = ? where id = ?")
                .param(java.sql.Timestamp.from(at)).param(id).update();
        return id;
    }

    private List<Long> ids(String query) throws Exception {
        return expectOk(host.get(schedulesOf(program) + query)).get("items").valueStream()
                .map(row -> row.get("id").asLong()).toList();
    }
}
