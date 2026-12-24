package com.gachibook.pricerange;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** 가격 구간 전체와 빈틈 응답 (003 api 2장) */
public record AdminPriceRangeList(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<AdminPriceRange> items,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<PriceRangeGap> gaps) {

    static AdminPriceRangeList from(List<PriceRange> ranges) {
        return new AdminPriceRangeList(
                ranges.stream()
                        .map(range -> new AdminPriceRange(range.getId(), range.getLowerBound(), range.getUpperBound(),
                                range.getVersion()))
                        .toList(),
                PriceRangeGaps.of(ranges));
    }

    public record AdminPriceRange(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int lowerBound,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"integer", "null"}, format = "int32",
                    description = "null이면 상한이 없다")
            Integer upperBound,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long version) {
    }
}
