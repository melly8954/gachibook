package com.gachibook.host.suspension;

import com.gachibook.host.profile.Host;
import com.gachibook.host.profile.HostInfo;
import com.gachibook.host.profile.HostKind;
import com.gachibook.host.profile.HostStatus;
import com.gachibook.host.review.NameHistoryItem;
import com.gachibook.image.UploadedImage;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/** 호스트 상세 (005 A-07) */
public record HostDetail(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long memberId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String memberName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) HostStatus status,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "마지막으로 입점이 승인된 시각")
        Instant approvedAt,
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
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "정지와 해제의 이력. 최신순")
        List<SuspensionItem> suspensions,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "승인된 활동명 변경. 최신순")
        List<NameHistoryItem> nameHistory,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "공개한 프로그램 수") long publicProgramCount) {

    public record SuspensionItem(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) SuspensionAction action,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                    description = "해제이면 null") String reason,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String operatorName,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant createdAt) {
    }

    static HostDetail of(Host host, String memberName, UploadedImage profileImage, List<SuspensionItem> suspensions,
            List<NameHistoryItem> nameHistory, long publicProgramCount) {
        HostInfo info = host.getInfo();
        return new HostDetail(host.getMemberId(), memberName, host.getStatus(), host.getApprovedAt(), info.getKind(),
                info.getActivityName(), info.getIntro(), info.getPhone(), info.getBusinessName(),
                info.getBusinessNumber(), profileImage, suspensions, nameHistory,
                publicProgramCount);
    }

    // 개인정보가 로그에 남지 않게 함 (012 FR-005)
    @Override
    public String toString() {
        return "HostDetail[가림]";
    }
}
