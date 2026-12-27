package com.gachibook.audit.admin;

import com.gachibook.audit.access.AccessConditions;
import com.gachibook.audit.access.AccessRecorder;
import com.gachibook.audit.access.AuditScreen;
import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 최고 관리자가 기록을 보는 곳. 회원의 이름으로 찾으면 그 조회도 남긴다 (012 FR-002, audit-api 6장)
 *
 * <p>찾은 다음에 기록하므로 방금 남긴 기록은 그 응답에 나오지 않는다.
 */
@Service
@Transactional
public class AuditViewService {

    private final AuditLogQuery actions;
    private final AccessLogQuery accesses;
    private final AccessRecorder recorder;

    public AuditViewService(AuditLogQuery actions, AccessLogQuery accesses, AccessRecorder recorder) {
        this.actions = actions;
        this.accesses = accesses;
        this.recorder = recorder;
    }

    /** 작업 기록의 한 쪽 */
    public PageResponse<AuditLogItem> findActions(AuditLogQuery.Condition condition, PageQuery page,
            long operatorId) {
        PageResponse<AuditLogItem> found = actions.find(condition, page);
        recorder.recordSearch(operatorId, AuditScreen.A_26,
                new AccessConditions().name("대상", searchedName(condition.target())));
        return found;
    }

    /** 접근 기록의 한 쪽 */
    public PageResponse<AccessLogItem> findAccesses(AccessLogQuery.Condition condition, PageQuery page,
            long operatorId) {
        PageResponse<AccessLogItem> found = accesses.find(condition, page);
        recorder.recordSearch(operatorId, AuditScreen.A_26,
                new AccessConditions().name("조회한 호스트", searchedName(condition.host()))
                        .name("대상 회원", searchedName(condition.target())));
        return found;
    }

    // 012 research R8: 회원 번호로만 찾으면 남기지 않음
    private static String searchedName(String search) {
        return search == null || AuditMembers.isNumber(search) ? null : search;
    }
}
