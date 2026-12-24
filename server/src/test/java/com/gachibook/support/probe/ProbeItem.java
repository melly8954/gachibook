package com.gachibook.support.probe;

import com.gachibook.common.persistence.AlreadyProcessedException;
import com.gachibook.common.persistence.MutableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/** 수정하고 처리하는 데이터의 시험용 예 */
@Entity
public class ProbeItem extends MutableEntity {

    public enum Status {
        PENDING,
        APPROVED
    }

    @Column(nullable = false, length = 100)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.PENDING;

    protected ProbeItem() {
    }

    public ProbeItem(String title) {
        this.title = title;
    }

    void rename(String title) {
        this.title = title;
    }

    void approve() {
        if (status != Status.PENDING) {
            throw new AlreadyProcessedException(status);
        }
        status = Status.APPROVED;
    }

    public String getTitle() {
        return title;
    }

    public Status getStatus() {
        return status;
    }
}
