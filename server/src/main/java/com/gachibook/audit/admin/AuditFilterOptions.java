package com.gachibook.audit.admin;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** 운영 기록의 조건에서 고를 값 (012 audit-api 4장) */
public record AuditFilterOptions(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "이름순. 비활성 계정도 있다")
        List<AuditOperator> operators) {

    /** 고를 수 있는 운영자 */
    public record AuditOperator(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String email,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean active) {
    }
}
