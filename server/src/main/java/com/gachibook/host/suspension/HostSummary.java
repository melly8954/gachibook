package com.gachibook.host.suspension;

import com.gachibook.common.privacy.PhoneMask;
import com.gachibook.host.profile.Host;
import com.gachibook.host.profile.HostStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/** 호스트 목록의 항목 (005 A-06) */
public record HostSummary(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long memberId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String activityName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String memberName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "가린 연락처", example = "010-****-5678")
        String maskedPhone,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) HostStatus status,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "마지막으로 입점이 승인된 시각")
        Instant approvedAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "공개한 프로그램 수") long publicProgramCount) {

    static HostSummary of(Host host, String memberName, long publicProgramCount) {
        return new HostSummary(host.getMemberId(), host.getInfo().getActivityName(), memberName,
                PhoneMask.mask(host.getInfo().getPhone()), host.getStatus(), host.getApprovedAt(), publicProgramCount);
    }
}
