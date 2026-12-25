package com.gachibook.host.suspension;

import com.gachibook.common.persistence.RecordEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/** 정지와 해제의 이력 (005 data-model 5장). 만든 시각이 처리 시각이다 */
@Entity
public class HostSuspension extends RecordEntity {

    static final int REASON_MAX_LENGTH = 500;

    @Column(nullable = false)
    private long memberId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private SuspensionAction action;

    @Column(length = REASON_MAX_LENGTH)
    private String reason;

    @Column(nullable = false)
    private long operatorId;

    protected HostSuspension() {
    }

    private HostSuspension(long memberId, SuspensionAction action, String reason, long operatorId) {
        this.memberId = memberId;
        this.action = action;
        this.reason = reason;
        this.operatorId = operatorId;
    }

    static HostSuspension suspended(long memberId, String reason, long operatorId) {
        return new HostSuspension(memberId, SuspensionAction.SUSPENDED, reason.strip(), operatorId);
    }

    static HostSuspension released(long memberId, long operatorId) {
        return new HostSuspension(memberId, SuspensionAction.RELEASED, null, operatorId);
    }

    public SuspensionAction getAction() {
        return action;
    }

    /** 정지 사유. 해제이면 null */
    public String getReason() {
        return reason;
    }
}
