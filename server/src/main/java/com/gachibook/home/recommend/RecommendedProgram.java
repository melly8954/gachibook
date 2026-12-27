package com.gachibook.home.recommend;

import com.gachibook.common.persistence.MutableEntity;
import com.gachibook.home.ExposurePeriod;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import java.time.Instant;

/** 추천 프로그램 (010 data-model 4장). 프로그램 행이 지워지면 DB가 함께 지운다 */
@Entity
public class RecommendedProgram extends MutableEntity {

    @Column(nullable = false, updatable = false, unique = true)
    private long programId;

    @Column(nullable = false)
    private Instant startsAt;

    @Column(nullable = false)
    private Instant endsAt;

    @Column(nullable = false)
    private int displayOrder;

    protected RecommendedProgram() {
    }

    RecommendedProgram(long programId, ExposurePeriod period, int displayOrder) {
        this.programId = programId;
        this.displayOrder = displayOrder;
        changePeriod(period);
    }

    void changePeriod(ExposurePeriod period) {
        this.startsAt = period.startsAt();
        this.endsAt = period.endsAt();
    }

    void moveTo(int displayOrder) {
        this.displayOrder = displayOrder;
    }

    public ExposurePeriod getPeriod() {
        return new ExposurePeriod(startsAt, endsAt);
    }
}
