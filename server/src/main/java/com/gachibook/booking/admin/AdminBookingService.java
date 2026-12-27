package com.gachibook.booking.admin;

import com.gachibook.audit.access.AccessConditions;
import com.gachibook.audit.access.AccessRecorder;
import com.gachibook.audit.access.AuditScreen;
import com.gachibook.booking.core.BookingRepository;
import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 운영자의 예약 조회 (011 FR-001)
 *
 * <p>접근 기록을 같은 트랜잭션에서 남긴다. 기록하지 못하면 보이지 않는다(012 FR-002, FR-006).
 */
@Service
@Transactional
public class AdminBookingService {

    private final AdminBookingQuery query;
    private final BookingRepository bookings;
    private final AccessRecorder access;

    public AdminBookingService(AdminBookingQuery query, BookingRepository bookings, AccessRecorder access) {
        this.query = query;
        this.bookings = bookings;
        this.access = access;
    }

    /** 예약 목록 */
    public PageResponse<AdminBookingItem> find(AdminBookingQuery.Condition condition, PageQuery page,
            long operatorId) {
        PageResponse<AdminBookingItem> found = query.find(condition, page);
        access.recordSearch(operatorId, AuditScreen.A_12, new AccessConditions()
                .name("예약자 이름", condition.guestName()).phone("예약자 연락처", condition.guestPhone()));
        return found;
    }

    /** 예약 상세 */
    public AdminBookingDetail get(long id, long operatorId) {
        AdminBookingDetail detail = query.get(id);
        // 탈퇴한 예약자는 응답에 없지만, 여는 것 자체를 남기므로 예약의 회원 번호로 적음 (012 integration 2장)
        access.recordDetail(operatorId, AuditScreen.A_13, bookings.findById(id).orElseThrow().getMemberId());
        return detail;
    }
}
