package com.gachibook.audit.purge;

import com.gachibook.common.persistence.RecordEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import java.util.List;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 개인정보를 지운 기록 (012 data-model 3장). 고치거나 지우는 일은 DB가 막는다 */
@Entity
public class PurgeLog extends RecordEntity {

    @Column(nullable = false, updatable = false)
    private long memberId;

    // 지운 항목의 이름
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, updatable = false)
    private List<String> items;

    @Column(nullable = false, updatable = false, length = 100)
    private String reason;

    @Column(nullable = false, updatable = false, length = 50)
    private String processedBy;

    protected PurgeLog() {
    }

    public PurgeLog(long memberId, List<String> items, String reason, String processedBy) {
        this.memberId = memberId;
        this.items = List.copyOf(items);
        this.reason = reason;
        this.processedBy = processedBy;
    }

    public long getMemberId() {
        return memberId;
    }

    public List<String> getItems() {
        return items;
    }

    public String getReason() {
        return reason;
    }

    public String getProcessedBy() {
        return processedBy;
    }
}
