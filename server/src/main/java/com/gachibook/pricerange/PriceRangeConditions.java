package com.gachibook.pricerange;

import static com.gachibook.pricerange.QPriceRange.priceRange;

import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.NumberPath;
import com.querydsl.jpa.JPAExpressions;
import java.util.Collection;

/** 가격 구간으로 거르는 조건. 손님 검색과 호스트의 목록이 같은 경계를 쓴다 (003 FR-003) */
public final class PriceRangeConditions {

    private PriceRangeConditions() {
    }

    /** 가격이 구간 가운데 하나에 드는지. 가격이 null이면 들지 않는다 */
    public static BooleanExpression isIn(NumberPath<Integer> price, Collection<Long> rangeIds) {
        return JPAExpressions.selectOne().from(priceRange)
                .where(priceRange.id.in(rangeIds), priceRange.lowerBound.loe(price),
                        priceRange.upperBound.isNull().or(priceRange.upperBound.gt(price)))
                .exists();
    }
}
