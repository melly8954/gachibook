package com.gachibook.pricerange;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** 손님 검색에 쓰는 가격 구간 응답 (003 api 1장) */
public record PublicPriceRangeList(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<PublicPriceRange> items) {

    static PublicPriceRangeList from(List<PriceRange> ranges) {
        return new PublicPriceRangeList(ranges.stream()
                .map(range -> new PublicPriceRange(range.getId(), range.getLowerBound(), range.getUpperBound()))
                .toList());
    }

    public record PublicPriceRange(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int lowerBound,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"integer", "null"}, format = "int32",
                    description = "null이면 상한이 없다")
            Integer upperBound) {
    }
}
