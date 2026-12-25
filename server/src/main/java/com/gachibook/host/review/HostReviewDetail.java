package com.gachibook.host.review;

import com.gachibook.host.profile.HostInfoView;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/** 입점 심사 상세 (005 A-05) */
public record HostReviewDetail(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ReviewType type,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ReviewStatus status,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long memberId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String memberName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant requestedAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                description = "반려하지 않았으면 null")
        String rejectReason,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long version,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "신청한 호스트 정보") HostInfoView content,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "그만둔 호스트의 다시 입점인지 여부")
        boolean returning) {

    static HostReviewDetail of(HostReview review, String memberName) {
        return new HostReviewDetail(review.getId(), review.getType(), review.getStatus(), review.getMemberId(),
                memberName, review.getRequestedAt(), review.getRejectReason(), review.getVersion(),
                HostInfoView.from(review.getInfo()), review.getPreviousActivityName() != null);
    }

    // 개인정보가 로그에 남지 않게 함 (012 FR-005)
    @Override
    public String toString() {
        return "HostReviewDetail[가림]";
    }
}
