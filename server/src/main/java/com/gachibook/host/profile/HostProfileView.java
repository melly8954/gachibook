package com.gachibook.host.profile;

import com.gachibook.host.review.HostReview;
import com.gachibook.host.review.ReviewStatus;
import com.gachibook.image.UploadedImage;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/** 호스트가 보는 자기 프로필 (005 host-api 2장) */
public record HostProfileView(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) HostKind kind,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String activityName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String intro,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "숫자만") String phone,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                description = "상호. 개인이면 null") String businessName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                description = "숫자만. 개인이면 null") String businessNumber,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"object", "null"},
                description = "사진이 없으면 null") UploadedImage profileImage,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "공간 사진. 보이는 순서")
        List<UploadedImage> spaceImages,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"object", "null"},
                description = "마지막 활동명 변경 요청. 없거나 승인되었으면 null") NameRequest nameRequest,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long version) {

    public record NameRequest(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String activityName,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, allowableValues = {"PENDING", "REJECTED"})
            ReviewStatus status,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                    description = "REJECTED에만 있음") String rejectReason,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant requestedAt) {

        static NameRequest from(HostReview review) {
            return new NameRequest(review.getInfo().getActivityName(), review.getStatus(), review.getRejectReason(),
                    review.getRequestedAt());
        }
    }

    static HostProfileView of(Host host, UploadedImage profileImage, List<UploadedImage> spaceImages,
            NameRequest nameRequest) {
        HostInfo info = host.getInfo();
        return new HostProfileView(info.getKind(), info.getActivityName(), info.getIntro(), info.getPhone(),
                info.getBusinessName(), info.getBusinessNumber(), profileImage, spaceImages, nameRequest,
                host.getVersion());
    }

    // 개인정보가 로그에 남지 않게 함 (012 FR-005)
    @Override
    public String toString() {
        return "HostProfileView[가림]";
    }
}
