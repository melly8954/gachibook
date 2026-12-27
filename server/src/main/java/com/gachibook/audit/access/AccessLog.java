package com.gachibook.audit.access;

import com.gachibook.common.persistence.RecordEntity;
import com.gachibook.operator.account.OperatorAccount;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.util.List;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 접근 기록 (012 data-model 2장). 고치거나 지우는 일은 DB가 막는다 */
@Entity
public class AccessLog extends RecordEntity {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 15)
    private AccessKind kind;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 10)
    private AccessActorType actorType;

    @Column(updatable = false)
    private Long operatorId;

    @Column(updatable = false, length = OperatorAccount.NAME_MAX_LENGTH)
    private String operatorName;

    @Column(updatable = false, length = 254)
    private String operatorEmail;

    @Column(updatable = false, length = 254)
    private String loginEmail;

    @Column(updatable = false)
    private Long hostMemberId;

    @Column(updatable = false, length = 4)
    private String screen;

    @Column(nullable = false, updatable = false)
    private Long[] subjectMemberIds;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, updatable = false)
    private List<AccessCondition> conditions;

    @Column(updatable = false)
    private Integer resultCount;

    @Column(updatable = false)
    private Boolean original;

    @Column(updatable = false, length = 500)
    private String reason;

    @Column(nullable = false, updatable = false, length = 64)
    private String clientAddress;

    protected AccessLog() {
    }

    private AccessLog(AccessKind kind, AccessActorType actorType, String screen, List<Long> subjects,
            List<AccessCondition> conditions, String clientAddress) {
        this.kind = kind;
        this.actorType = actorType;
        this.screen = screen;
        this.subjectMemberIds = subjects.toArray(Long[]::new);
        this.conditions = List.copyOf(conditions);
        this.clientAddress = clientAddress;
    }

    /** 호스트가 예약자의 정보를 본 기록 (012 FR-012) */
    public static AccessLog byHost(long hostMemberId, AccessKind kind, String screen, List<Long> subjects,
            List<AccessCondition> conditions, String clientAddress) {
        AccessLog log = new AccessLog(kind, AccessActorType.HOST, screen, subjects, conditions, clientAddress);
        log.hostMemberId = hostMemberId;
        return log;
    }

    public List<Long> getSubjectMemberIds() {
        return List.of(subjectMemberIds);
    }

    public List<AccessCondition> getConditions() {
        return conditions;
    }
}
