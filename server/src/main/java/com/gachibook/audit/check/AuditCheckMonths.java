package com.gachibook.audit.check;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;

/** 달마다의 점검 상태 (012 audit-api 5장) */
public record AuditCheckMonths(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "최신 달부터 최대 12개")
        List<AuditCheckMonth> months) {

    /** 한 달의 점검 상태 */
    public record AuditCheckMonth(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, type = "string", example = "2026-11") YearMonth month,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}, format = "date-time",
                    description = "점검하지 않았으면 null") Instant checkedAt,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                    description = "표시한 최고 관리자의 이름. 점검하지 않았으면 null") String checkedBy,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) String memo) {

        /** @param check 점검하지 않았으면 null */
        static AuditCheckMonth of(YearMonth month, AuditCheck check) {
            return check == null ? new AuditCheckMonth(month, null, null, null)
                    : new AuditCheckMonth(month, check.getCreatedAt(), check.getOperatorName(), check.getMemo());
        }
    }
}
