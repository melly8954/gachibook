package com.gachibook.pricerange;

import com.gachibook.common.persistence.MutableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;

/** 가격 구간. 하한 이상 상한 미만이고, 상한이 null이면 끝이 없다 (003 FR-003, data-model 5장) */
@Entity
public class PriceRange extends MutableEntity {

    @Column(nullable = false)
    private int lowerBound;

    private Integer upperBound;

    @Column(nullable = false)
    private int displayOrder;

    protected PriceRange() {
    }

    PriceRange(int lowerBound, Integer upperBound, int displayOrder) {
        this.lowerBound = lowerBound;
        this.upperBound = upperBound;
        this.displayOrder = displayOrder;
    }

    void change(int lowerBound, Integer upperBound) {
        this.lowerBound = lowerBound;
        this.upperBound = upperBound;
    }

    void moveTo(int displayOrder) {
        this.displayOrder = displayOrder;
    }

    boolean overlaps(int otherLower, Integer otherUpper) {
        return (otherUpper == null || lowerBound < otherUpper) && (upperBound == null || otherLower < upperBound);
    }

    public int getLowerBound() {
        return lowerBound;
    }

    public Integer getUpperBound() {
        return upperBound;
    }

    public int getDisplayOrder() {
        return displayOrder;
    }
}
