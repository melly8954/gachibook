package com.gachibook.program;

import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.support.ProgramApiTestBase;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 일정이 있는 프로그램의 유형과 소요 시간 (006 FR-002, FR-004, research R4). 소요 시간은 150분이다 */
class ProgramScheduleRuleTest extends ProgramApiTestBase {

    private static final Duration DAY = Duration.ofDays(1);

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
    void 일정이_하나라도_남아_있으면_유형을_바꿀_수_없다() throws Exception {
        Map<String, Object> single = with(form, "type", "SINGLE");
        ProgramSchedule schedule = newSchedule(program, DAY, DAY.multipliedBy(2));

        expectInvalid(update(host, program, single), "type");
        cancelSchedule(schedule);
        expectInvalid(update(host, program, single), "type");
        expectOk(update(host, program, with(form, "title", "새 제목")));

        expectNull(deleteSchedule(host, program, schedule.getId(), 0));
        expectOk(update(host, program, single));
    }

    @Test
    void 일정이_있으면_유형과_소요_시간을_비울_수_없다() throws Exception {
        newSchedule(program, DAY, DAY.multipliedBy(2));
        Map<String, Object> emptied = with(with(form, "type", null), "durationMinutes", null);

        expectInvalid(update(host, program, emptied), "type", "durationMinutes");
        // 공개한 뒤에도 같은 칸의 오류는 하나
        expectOk(publish(host, program));
        expectInvalid(update(host, program, emptied), "type", "durationMinutes");
    }

    @Test
    void 끝나지_않은_일정의_회차가_겹치게_늘릴_수_없다() throws Exception {
        newSchedule(program, DAY, DAY.multipliedBy(9), DAY.multipliedBy(9).plusMinutes(200));

        expectInvalid(update(host, program, with(form, "durationMinutes", 201)), "durationMinutes");
        // 맞닿는 것은 겹침이 아님
        expectOk(update(host, program, with(form, "durationMinutes", 200)));
        expectOk(update(host, program, with(form, "durationMinutes", 10)));
    }

    @Test
    void 진행_중인_일정도_겹치면_거절한다() throws Exception {
        newSchedule(program, DAY.negated(), DAY, DAY.plusMinutes(200));

        expectInvalid(update(host, program, with(form, "durationMinutes", 201)), "durationMinutes");
    }

    @Test
    void 취소되거나_끝난_일정은_겹쳐도_된다() throws Exception {
        newSchedule(program, Duration.ofMinutes(-200), Duration.ZERO);
        cancelSchedule(newSchedule(program, DAY, DAY.plusMinutes(200)));

        expectOk(update(host, program, with(form, "durationMinutes", 1440)));
    }
}
