package com.gachibook.pricerange;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class PriceRangeGapsTest {

    @Test
    void 이어져_있으면_빈틈이_없다() {
        assertThat(PriceRangeGaps.of(List.of(range(0, 1), range(1, 30000), range(30000, null)))).isEmpty();
    }

    @Test
    void 가운데가_비면_그_범위다() {
        assertThat(PriceRangeGaps.of(List.of(range(0, 10), range(20, 30), range(40, null))))
                .containsExactly(new PriceRangeGap(10, 20), new PriceRangeGap(30, 40));
    }

    @Test
    void 처음이_0원이_아니면_앞이_빈틈이다() {
        assertThat(PriceRangeGaps.of(List.of(range(1, null)))).containsExactly(new PriceRangeGap(0, 1));
    }

    @Test
    void 마지막_상한이_있으면_끝이_없는_빈틈이다() {
        assertThat(PriceRangeGaps.of(List.of(range(0, 10)))).containsExactly(new PriceRangeGap(10, null));
    }

    @Test
    void 구간이_없으면_전체가_빈틈이다() {
        assertThat(PriceRangeGaps.of(List.of())).containsExactly(new PriceRangeGap(0, null));
    }

    @Test
    void 표시_순서와_상관없이_같다() {
        assertThat(PriceRangeGaps.of(List.of(range(40, null), range(0, 10), range(20, 30))))
                .containsExactly(new PriceRangeGap(10, 20), new PriceRangeGap(30, 40));
    }

    private static PriceRange range(int lower, Integer upper) {
        return new PriceRange(lower, upper, 1);
    }
}
