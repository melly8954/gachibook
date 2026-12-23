package com.gachibook.common.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** 실패 응답의 오류 내용 (001 api-common 2장) */
public record ApiError(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ErrorCode code,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "사용자에게 그대로 보여 줄 문장") String message,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true,
                description = "VALIDATION_FAILED에만 있고 그 밖에는 null")
        List<FieldError> fieldErrors,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true, types = {"object", "null"},
                additionalProperties = Schema.AdditionalPropertiesValue.TRUE,
                description = "코드별 추가 값. 없으면 null")
        Object details,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "서버 로그의 요청 추적 번호") String traceId) {

    @Schema(name = "ApiFieldError")
    public record FieldError(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED,
                    description = "요청 본문의 경로. 예: schedules[0].startAt. 특정 칸의 오류가 아니면 빈 문자열")
            String field,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String message) {
    }
}
