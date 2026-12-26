package com.gachibook.program.schedule;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.Instant;

/** 일정의 회차 (006 data-model 4장) */
@Embeddable
public class ScheduleSession {

    @Column(nullable = false)
    private int sessionNo;

    @Column(nullable = false)
    private Instant startAt;

    protected ScheduleSession() {
    }

    ScheduleSession(int sessionNo, Instant startAt) {
        this.sessionNo = sessionNo;
        this.startAt = startAt;
    }

    public Instant getStartAt() {
        return startAt;
    }
}
