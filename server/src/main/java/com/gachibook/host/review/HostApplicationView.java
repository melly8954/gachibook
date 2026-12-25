package com.gachibook.host.review;

import com.gachibook.host.profile.HostInfoView;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/** 회원에게 보이는 입점 상태 (005 host-api 1장) */
public record HostApplicationView(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) HostApplicationState state,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"object", "null"},
                description = "PENDING과 REJECTED면 그 신청, RESIGNED면 보관한 프로필, 그 밖에는 null")
        HostInfoView content,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}, format = "date-time",
                description = "PENDING과 REJECTED에만 있음")
        Instant requestedAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                description = "REJECTED에만 있음")
        String rejectReason) {
}
