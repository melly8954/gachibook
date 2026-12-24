package com.gachibook.pricerange;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/** 가격 구간 수정 요청 */
public record PriceRangeUpdateForm(
        @NotNull(message = "하한을 입력해 주세요.") @PositiveOrZero(message = "하한은 0원 이상이어야 합니다.")
        Integer lowerBound,
        @Schema(types = {"integer", "null"}, format = "int32", description = "비우면 상한이 없다") Integer upperBound,
        @NotNull(message = "화면에서 본 버전이 필요합니다.") Long version) {
}
