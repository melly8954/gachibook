package com.gachibook.host.review;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/** 심사 목록의 항목 (005 A-04) */
public record HostReviewSummary(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ReviewType type,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "요청한 활동명") String activityName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                description = "요청할 때의 활동명. 처음 입점이면 null")
        String previousActivityName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String memberName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant requestedAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ReviewStatus status) {

    static HostReviewSummary of(HostReview review, String memberName) {
        return new HostReviewSummary(review.getId(), review.getType(), review.getInfo().getActivityName(),
                review.getPreviousActivityName(), memberName, review.getRequestedAt(), review.getStatus());
    }
}
