package com.gachibook.program;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/** 호스트의 프로그램 목록의 항목 (006 H-03) */
public record ProgramSummary(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String title,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) String coverImageUrl,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) ProgramType type,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ProgramDisplayStatus status,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean categoryHidden,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "예약 가능한 일정 수") long upcomingScheduleCount,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "처리를 기다리는 신청 수")
        long pendingBookingCount,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"integer", "null"}, format = "int32")
        Integer price,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) ConfirmMode confirmMode,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant updatedAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long version) {

    static ProgramSummary of(Program program, String coverImageUrl, boolean categoryHidden,
            long upcomingScheduleCount, long pendingBookingCount) {
        ProgramContent content = program.getContent();
        return new ProgramSummary(program.getId(), content.getTitle(), coverImageUrl, content.getType(),
                program.getDisplayStatus(), categoryHidden, upcomingScheduleCount, pendingBookingCount,
                content.getPrice(), content.getConfirmMode(), program.getUpdatedAt(), program.getVersion());
    }
}
