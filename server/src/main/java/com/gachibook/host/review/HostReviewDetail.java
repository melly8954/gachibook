package com.gachibook.host.review;

import com.gachibook.host.profile.HostInfoView;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/** 심사 상세 (005 A-05). 종류에 해당하지 않는 칸은 null이다 */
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
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"object", "null"},
                description = "신청한 호스트 정보. ONBOARDING에만 있음")
        HostInfoView content,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"boolean", "null"},
                description = "그만둔 호스트의 다시 입점인지 여부. ONBOARDING에만 있음")
        Boolean returning,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                description = "요청한 활동명. NAME_CHANGE에만 있음")
        String activityName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                description = "요청할 때의 활동명. NAME_CHANGE에만 있음")
        String previousActivityName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"array", "null"},
                description = "승인된 활동명 변경. 최신순. NAME_CHANGE에만 있음")
        List<NameHistoryItem> nameHistory) {

    static HostReviewDetail onboarding(HostReview review, String memberName) {
        return of(review, memberName, HostInfoView.from(review.getInfo()), review.getPreviousActivityName() != null,
                null, null, null);
    }

    static HostReviewDetail nameChange(HostReview review, String memberName, List<NameHistoryItem> nameHistory) {
        return of(review, memberName, null, null, review.getInfo().getActivityName(),
                review.getPreviousActivityName(), nameHistory);
    }

    private static HostReviewDetail of(HostReview review, String memberName, HostInfoView content, Boolean returning,
            String activityName, String previousActivityName, List<NameHistoryItem> nameHistory) {
        return new HostReviewDetail(review.getId(), review.getType(), review.getStatus(), review.getMemberId(),
                memberName, review.getRequestedAt(), review.getRejectReason(), review.getVersion(),
                content, returning, activityName, previousActivityName, nameHistory);
    }

    // 개인정보가 로그에 남지 않게 함 (012 FR-005)
    @Override
    public String toString() {
        return "HostReviewDetail[가림]";
    }
}
