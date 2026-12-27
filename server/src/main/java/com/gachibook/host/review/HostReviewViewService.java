package com.gachibook.host.review;

import com.gachibook.audit.access.AccessRecorder;
import com.gachibook.audit.access.AuditScreen;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 운영자가 원본 개인정보가 있는 심사 상세를 보는 곳. 기록하지 못하면 보이지 않는다 (012 FR-002, FR-006) */
@Service
@Transactional
public class HostReviewViewService {

    private final HostReviewQuery query;
    private final AccessRecorder access;

    public HostReviewViewService(HostReviewQuery query, AccessRecorder access) {
        this.query = query;
        this.access = access;
    }

    /** 심사 상세 */
    public HostReviewDetail get(long id, long operatorId) {
        HostReviewDetail detail = query.get(id);
        access.recordDetail(operatorId, AuditScreen.A_05, detail.memberId());
        return detail;
    }
}
