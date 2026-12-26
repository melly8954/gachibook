package com.gachibook.booking.host;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/** 예약 목록의 조건에서 고를 수 있는 것. 예약을 받은 적이 있는 것만 있다 (008 research R11) */
public record BookingFilterOptions(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "제목 순") List<ProgramOption> programs,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "고른 프로그램의 일정. 첫 회차 최신순")
        List<ScheduleOption> schedules) {

    @Schema(name = "BookingProgramOption")
    public record ProgramOption(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String title,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean deleted) {
    }

    @Schema(name = "BookingScheduleOption")
    public record ScheduleOption(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant firstSessionStartAt,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int sessionCount,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean cancelled) {
    }
}
