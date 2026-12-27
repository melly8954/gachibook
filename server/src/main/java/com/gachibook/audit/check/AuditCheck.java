package com.gachibook.audit.check;

import com.gachibook.common.persistence.RecordEntity;
import com.gachibook.operator.account.OperatorAccount;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import java.time.LocalDate;
import java.time.YearMonth;

/** 한 달의 기록을 점검했다는 표시 (012 data-model 4장). 고치거나 지우는 일은 DB가 막는다 */
@Entity
public class AuditCheck extends RecordEntity {

    static final int MEMO_MAX_LENGTH = 500;

    // 그 달의 1일
    @Column(nullable = false, updatable = false, unique = true)
    private LocalDate month;

    @Column(nullable = false, updatable = false)
    private long operatorId;

    @Column(nullable = false, updatable = false, length = OperatorAccount.NAME_MAX_LENGTH)
    private String operatorName;

    @Column(nullable = false, updatable = false, length = 254)
    private String operatorEmail;

    @Column(updatable = false, length = MEMO_MAX_LENGTH)
    private String memo;

    protected AuditCheck() {
    }

    public AuditCheck(YearMonth month, OperatorAccount operator, String memo) {
        this.month = month.atDay(1);
        this.operatorId = operator.getId();
        this.operatorName = operator.getName();
        this.operatorEmail = operator.getEmail();
        this.memo = memo;
    }

    public YearMonth getMonth() {
        return YearMonth.from(month);
    }

    public String getOperatorName() {
        return operatorName;
    }

    public String getMemo() {
        return memo;
    }
}
