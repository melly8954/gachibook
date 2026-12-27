package com.gachibook.audit.admin;

import io.swagger.v3.oas.annotations.media.Schema;

/** 기록에 나오는 회원. 이름은 기록하지 않고 볼 때 읽는다 (012 FR-009, data-model 7장) */
public record AuditMember(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long memberId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                description = "탈퇴해 삭제 예정 시각이 지났으면 null") String name,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                description = "호스트가 아니거나 탈퇴해 삭제 예정 시각이 지났으면 null") String activityName) {
}
