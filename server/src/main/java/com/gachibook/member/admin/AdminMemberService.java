package com.gachibook.member.admin;

import com.gachibook.audit.access.AccessConditions;
import com.gachibook.audit.access.AccessRecorder;
import com.gachibook.audit.access.AuditScreen;
import com.gachibook.booking.admin.AdminBookingQuery;
import com.gachibook.booking.admin.MemberBookingItem;
import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 운영자의 회원 조회 (011 FR-003)
 *
 * <p>접근 기록을 같은 트랜잭션에서 남긴다. 기록하지 못하면 보이지 않는다(012 FR-002, FR-006).
 * 원본 이메일과 연락처는 상세에만 있다.
 */
@Service
@Transactional
public class AdminMemberService {

    private final AdminMemberQuery members;
    private final AdminBookingQuery bookings;
    private final AccessRecorder access;

    public AdminMemberService(AdminMemberQuery members, AdminBookingQuery bookings, AccessRecorder access) {
        this.members = members;
        this.bookings = bookings;
        this.access = access;
    }

    /** 회원 목록 */
    public PageResponse<AdminMemberItem> find(AdminMemberQuery.Condition condition, PageQuery page, long operatorId) {
        PageResponse<AdminMemberItem> found = members.find(condition, page);
        access.recordSearch(operatorId, AuditScreen.A_08,
                new AccessConditions().name("이름", condition.name()).email("이메일", condition.email()));
        return found;
    }

    /** 회원 상세 */
    public AdminMemberDetail get(long memberId, long operatorId) {
        AdminMemberDetail detail = members.get(memberId);
        access.recordDetail(operatorId, AuditScreen.A_09, memberId);
        return detail;
    }

    /** 회원이 손님으로 한 예약. 신청 최신순이다 */
    @Transactional(readOnly = true)
    public PageResponse<MemberBookingItem> findBookings(long memberId, PageQuery page) {
        members.requireExists(memberId);
        return bookings.findOfMember(memberId, page);
    }
}
