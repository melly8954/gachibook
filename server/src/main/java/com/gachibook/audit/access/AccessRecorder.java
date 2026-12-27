package com.gachibook.audit.access;

import com.gachibook.audit.ClientAddress;
import com.gachibook.operator.account.OperatorAccount;
import com.gachibook.operator.account.OperatorAccountRepository;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 개인정보를 본 기록과 로그인 기록을 남기는 곳 (012 FR-002, FR-003, FR-012)
 *
 * <p>조회하는 트랜잭션에서만 부른다. 남기지 못하면 조회도 실패해 정보가 나가지 않는다(012 FR-006, research R2).
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class AccessRecorder {

    private final AccessLogRepository logs;
    private final OperatorAccountRepository operators;

    public AccessRecorder(AccessLogRepository logs, OperatorAccountRepository operators) {
        this.logs = logs;
        this.operators = operators;
    }

    /** 운영자가 회원의 원본 개인정보가 있는 상세를 연 기록 */
    public void recordDetail(long operatorId, AuditScreen screen, long memberId) {
        logs.save(AccessLog.detail(operator(operatorId), screen, memberId, ClientAddress.current()));
    }

    /**
     * 운영자가 개인정보로 목록을 찾은 기록
     *
     * @param conditions 개인정보로 찾은 항목. 비어 있으면 남기지 않는다
     */
    public void recordSearch(long operatorId, AuditScreen screen, AccessConditions conditions) {
        List<AccessCondition> searched = conditions.toList();
        if (!searched.isEmpty()) {
            logs.save(AccessLog.search(operator(operatorId), screen, searched, ClientAddress.current()));
        }
    }

    /**
     * 운영자가 목록을 내려받은 기록
     *
     * @param conditions 걸러 둔 조건 전부
     * @param reason 원본을 내려받는 사유. 가린 파일이면 null
     */
    public void recordExport(long operatorId, AuditScreen screen, AccessConditions conditions, int count,
            boolean original, String reason) {
        logs.save(AccessLog.export(operator(operatorId), screen, conditions.toList(), count, original, reason,
                ClientAddress.current()));
    }

    /**
     * 호스트가 예약자 목록을 본 기록
     *
     * @param guestIds 이름이나 연락처가 보인 예약자. 아무도 없고 찾지도 않았으면 남기지 않는다
     */
    public void recordHostList(long hostMemberId, List<Long> guestIds, AccessConditions conditions) {
        List<AccessCondition> searched = conditions.toList();
        if (!guestIds.isEmpty() || !searched.isEmpty()) {
            logs.save(AccessLog.byHost(hostMemberId, guestIds.isEmpty() ? AccessKind.SEARCH : AccessKind.LIST,
                    AuditScreen.H_07.code(), guestIds, searched, ClientAddress.current()));
        }
    }

    /** 호스트가 예약자의 이름이나 연락처가 있는 상세를 본 기록 */
    public void recordHostDetail(long hostMemberId, long guestId) {
        logs.save(AccessLog.byHost(hostMemberId, AccessKind.DETAIL, AuditScreen.H_08.code(), List.of(guestId),
                List.of(), ClientAddress.current()));
    }

    /** 관리자 콘솔의 로그인을 마친 기록 */
    public void recordLogin(OperatorAccount operator) {
        logs.save(AccessLog.loginSuccess(operator, ClientAddress.current()));
    }

    /**
     * 관리자 콘솔의 로그인이 거절된 기록
     *
     * @param email 입력한 이메일. 비교용으로 정리한 값이다
     */
    public void recordLoginFailure(String email) {
        logs.save(AccessLog.loginFailure(operators.findByEmail(email).map(OperatorAccount::getId).orElse(null), email,
                ClientAddress.current()));
    }

    private OperatorAccount operator(long id) {
        return operators.findById(id).orElseThrow(() -> new IllegalStateException("없는 운영자의 조회: " + id));
    }
}
