package com.gachibook.pricerange;

import io.swagger.v3.oas.annotations.media.Schema;

/** 어느 가격 구간에도 들지 않는 범위 (003 FR-003) */
public record PriceRangeGap(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "이 값을 포함한다") int from,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"integer", "null"}, format = "int32",
                description = "이 값은 포함하지 않는다. null이면 끝이 없다")
        Integer to) {
}
