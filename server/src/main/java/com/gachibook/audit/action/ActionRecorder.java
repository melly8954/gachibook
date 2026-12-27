package com.gachibook.audit.action;

import com.gachibook.audit.ClientAddress;
import com.gachibook.operator.account.OperatorAccount;
import com.gachibook.operator.account.OperatorAccountRepository;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 운영자의 작업 기록을 남기는 곳 (012 FR-001)
 *
 * <p>처리하는 트랜잭션에서만 부른다. 남기지 못하면 처리도 되돌아가고, 처리가 거절되면 기록도 되돌아간다(012 FR-006, research R2).
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class ActionRecorder {

    private final AuditLogRepository logs;
    private final OperatorAccountRepository operators;

    public ActionRecorder(AuditLogRepository logs, OperatorAccountRepository operators) {
        this.logs = logs;
        this.operators = operators;
    }

    /** 사유를 받지 않는 작업의 기록 */
    public void record(long operatorId, AuditAction action, AuditTarget target, List<AuditChange> changes) {
        record(operatorId, action, target, null, changes);
    }

    /**
     * 작업의 기록
     *
     * @param reason 운영자가 입력한 사유. 입력하지 않았으면 null
     */
    public void record(long operatorId, AuditAction action, AuditTarget target, String reason,
            List<AuditChange> changes) {
        OperatorAccount operator = operators.findById(operatorId)
                .orElseThrow(() -> new IllegalStateException("없는 운영자의 작업: " + operatorId));
        logs.save(new AuditLog(operator, action, target, reason, changes, ClientAddress.current()));
    }
}
