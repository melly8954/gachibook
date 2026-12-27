package com.gachibook.audit.action;

import com.gachibook.common.persistence.RecordEntity;
import com.gachibook.operator.account.OperatorAccount;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.util.List;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 작업 기록 (012 data-model 1장). 고치거나 지우는 일은 DB가 막는다 */
@Entity
public class AuditLog extends RecordEntity {

    @Column(nullable = false, updatable = false)
    private long operatorId;

    @Column(nullable = false, updatable = false, length = OperatorAccount.NAME_MAX_LENGTH)
    private String operatorName;

    @Column(nullable = false, updatable = false, length = 254)
    private String operatorEmail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 40)
    private AuditAction action;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private AuditTargetType targetType;

    @Column(updatable = false)
    private Long targetId;

    @Column(updatable = false, length = 320)
    private String targetName;

    @Column(updatable = false)
    private Long memberId;

    @Column(length = 500)
    private String reason;

    // 회원의 개인정보를 지울 때만 null이 됨
    @JdbcTypeCode(SqlTypes.JSON)
    private List<AuditChange> changes;

    @Column(nullable = false, updatable = false, length = 64)
    private String clientAddress;

    protected AuditLog() {
    }

    public AuditLog(OperatorAccount operator, AuditAction action, AuditTarget target, String reason,
            List<AuditChange> changes, String clientAddress) {
        this.operatorId = operator.getId();
        this.operatorName = operator.getName();
        this.operatorEmail = operator.getEmail();
        this.action = action;
        this.targetType = action.targetType();
        this.targetId = target.id();
        this.targetName = target.name();
        this.memberId = target.memberId();
        this.reason = reason;
        this.changes = List.copyOf(changes);
        this.clientAddress = clientAddress;
    }

    /** 바뀐 항목. 탈퇴한 회원의 정보라 비웠으면 null */
    public List<AuditChange> getChanges() {
        return changes;
    }
}
