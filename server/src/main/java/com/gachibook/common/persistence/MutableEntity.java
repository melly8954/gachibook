package com.gachibook.common.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.Version;
import java.time.Instant;
import org.springframework.data.annotation.LastModifiedDate;

/** 사용자가 고치거나 처리하는 데이터의 공통 열 (001 data-model 2장) */
@MappedSuperclass
public abstract class MutableEntity extends RecordEntity {

    // 001 FR-022: 먼저 바뀐 데이터를 덮어쓰지 않기 위한 버전
    @Version
    @Column(nullable = false)
    private long version;

    @LastModifiedDate
    @Column(nullable = false)
    private Instant updatedAt;

    public long getVersion() {
        return version;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
