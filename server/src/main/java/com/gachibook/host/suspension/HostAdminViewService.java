package com.gachibook.host.suspension;

import com.gachibook.audit.access.AccessConditions;
import com.gachibook.audit.access.AccessRecorder;
import com.gachibook.audit.access.AuditScreen;
import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 운영자가 호스트의 개인정보를 보거나 이름으로 찾는 곳. 기록하지 못하면 보이지 않는다 (012 FR-002, FR-006) */
@Service
@Transactional
public class HostAdminViewService {

    private final HostAdminQuery query;
    private final AccessRecorder access;

    public HostAdminViewService(HostAdminQuery query, AccessRecorder access) {
        this.query = query;
        this.access = access;
    }

    /** 호스트 목록 */
    public PageResponse<HostSummary> find(HostAdminQuery.Condition condition, PageQuery page, long operatorId) {
        PageResponse<HostSummary> found = query.find(condition, page);
        access.recordSearch(operatorId, AuditScreen.A_06,
                new AccessConditions().name("이름", condition.memberName()));
        return found;
    }

    /** 호스트 상세 */
    public HostDetail get(long memberId, long operatorId) {
        HostDetail detail = query.get(memberId);
        access.recordDetail(operatorId, AuditScreen.A_07, memberId);
        return detail;
    }
}
