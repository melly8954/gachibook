package com.gachibook.pricerange;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** 0원부터 끝없이 이어지는 범위에서 빈틈을 찾는 계산 (003 research R9) */
final class PriceRangeGaps {

    private PriceRangeGaps() {
    }

    /** 서로 겹치지 않는 구간들의 빈틈. 받는 순서는 상관없다 */
    static List<PriceRangeGap> of(List<PriceRange> ranges) {
        List<PriceRange> sorted = ranges.stream().sorted(Comparator.comparingInt(PriceRange::getLowerBound)).toList();
        List<PriceRangeGap> gaps = new ArrayList<>();
        int covered = 0;
        for (PriceRange range : sorted) {
            if (range.getLowerBound() > covered) {
                gaps.add(new PriceRangeGap(covered, range.getLowerBound()));
            }
            if (range.getUpperBound() == null) {
                return gaps;
            }
            covered = range.getUpperBound();
        }
        gaps.add(new PriceRangeGap(covered, null));
        return gaps;
    }
}
