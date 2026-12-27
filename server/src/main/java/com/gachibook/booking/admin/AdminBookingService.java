package com.gachibook.booking.admin;

import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 운영자의 예약 조회 (011 FR-001)
 *
 * <p>012의 접근 기록을 같은 트랜잭션에 더할 수 있게 조회마다 메서드 하나로 끝내고 보는 운영자를 받는다(011 integration 3장).
 */
@Service
@Transactional(readOnly = true)
public class AdminBookingService {

    private final AdminBookingQuery query;

    public AdminBookingService(AdminBookingQuery query) {
        this.query = query;
    }

    /** 예약 목록 */
    public PageResponse<AdminBookingItem> find(AdminBookingQuery.Condition condition, PageQuery page,
            long operatorId) {
        return query.find(condition, page);
    }

    /** 예약 상세 */
    public AdminBookingDetail get(long id, long operatorId) {
        return query.get(id);
    }
}
