package com.gachibook.audit.action;

import io.swagger.v3.oas.annotations.media.Schema;

/** 바뀐 항목 하나. 이름과 값은 기록할 때 화면에 보이던 글이다 (012 research R6) */
public record AuditChange(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String label,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                description = "새로 생긴 값이면 null") String before,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                description = "없어진 값이면 null") String after) {
}
