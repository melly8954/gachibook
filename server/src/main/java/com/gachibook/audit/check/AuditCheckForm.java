package com.gachibook.audit.check;

import com.gachibook.common.validation.MaxCharacters;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.time.YearMonth;

/** 점검 완료 표시 요청 (012 FR-011, audit-api 5장) */
public record AuditCheckForm(
        @Schema(type = "string", example = "2026-11", description = "점검한 달")
        @NotNull(message = "점검한 달을 골라 주십시오.") YearMonth month,
        @Schema(types = {"string", "null"}, description = "선택")
        @MaxCharacters(value = AuditCheck.MEMO_MAX_LENGTH, message = "메모는 500자까지 쓸 수 있습니다.") String memo) {

    public AuditCheckForm {
        memo = memo == null || memo.isBlank() ? null : memo.strip();
    }
}
