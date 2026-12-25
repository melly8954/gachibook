package com.gachibook.host.review;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/** 승인된 활동명 변경 하나. 다시 입점하면서 바꾼 이름도 들어간다 (005 data-model 3장) */
public record NameHistoryItem(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String previousActivityName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String activityName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "승인한 운영자") String operatorName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant reviewedAt) {
}
