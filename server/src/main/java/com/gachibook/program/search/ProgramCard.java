package com.gachibook.program.search;

import com.gachibook.category.PublicCategoryList.PublicCategory;
import com.gachibook.program.ProgramLevel;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/** 프로그램 카드 (007 program-search-api 2장) */
public record ProgramCard(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String title,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String hostActivityName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String coverImageUrl,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) PublicCategory category,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "시·군·구. 없는 지역은 시·도")
        String regionName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ProgramLevel level,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int durationMinutes,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int price,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) CardSchedule schedule,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED,
                description = "schedule이 OPEN이면 나머지 신청 가능한 일정, 아니면 나머지 시작 전 일정의 수")
        int otherScheduleCount,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<ScheduleView.Badge> badges) {

    /** 카드에 보일 일정 */
    public record CardSchedule(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant firstStartAt,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ScheduleView.Status status,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int remainingSeats) {
    }
}
