package com.gachibook.audit.admin;

import com.gachibook.audit.action.AuditAction;
import com.gachibook.audit.action.AuditTargetType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/** 작업 기록 한 줄. 전후 값은 길 수 있어 따로 읽는다 (012 audit-api 1장) */
public record AuditLogItem(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant createdAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long operatorId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "처리할 때의 이름") String operatorName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "처리할 때의 이메일") String operatorEmail,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AuditAction action,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AuditTargetType targetType,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"integer", "null"}, format = "int64",
                description = "순서 바꾸기와 점검이면 null") Long targetId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                description = "기록할 때의 대상 이름. 대상이 호스트이면 null") String targetName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true,
                description = "대상인 호스트. 대상이 호스트가 아니면 null") AuditMember member,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) String reason,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED,
                description = "탈퇴한 회원의 정보라 사유와 전후 값을 지웠는지") boolean erased,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "접속 위치") String clientAddress) {
}
