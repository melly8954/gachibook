package com.gachibook.program.schedule;

import com.gachibook.program.ProgramContent;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** 호스트가 보는 일정. 목록의 행도 같다 (006 program-api 2장) */
public record ScheduleDetail(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ScheduleStatus status,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED,
                description = "첫 회차가 시작되었는지. 참이거나 취소됐으면 수정, 정원 변경, 취소를 할 수 없다")
        boolean started,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "예정 일정의 예약 마감이 지났는지")
        boolean bookingClosed,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "시간 순서") List<Session> sessions,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int capacity,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) String cancelReason,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}, format = "date-time")
        Instant cancelledAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long version) {

    @Schema(name = "ScheduleSession")
    public record Session(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant startAt,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant endAt) {
    }

    /** @param program 일정이 있으므로 소요 시간이 있는 내용 */
    static ScheduleDetail of(ProgramSchedule schedule, ProgramContent program, Instant now) {
        ScheduleStatus status = schedule.statusAt(now);
        Duration duration = Duration.ofMinutes(program.getDurationMinutes());
        // 작성 중 프로그램은 예약 마감이 비어 있을 수 있음. 그동안은 시작할 때 마감하는 것으로 봄
        int closeHours = program.getBookingCloseHours() == null ? 0 : program.getBookingCloseHours();
        // 006 FR-012: 마감은 저장하지 않고 프로그램의 지금 값으로 계산해 모든 예정 일정에 바로 적용
        Instant closeAt = schedule.getFirstStartAt().minus(Duration.ofHours(closeHours));
        return new ScheduleDetail(schedule.getId(), status, schedule.isStartedAt(now),
                status == ScheduleStatus.UPCOMING && !closeAt.isAfter(now),
                schedule.getStartAts().stream().map(startAt -> new Session(startAt, startAt.plus(duration))).toList(),
                schedule.getCapacity(), schedule.getCancelReason(), schedule.getCancelledAt(), schedule.getVersion());
    }
}
