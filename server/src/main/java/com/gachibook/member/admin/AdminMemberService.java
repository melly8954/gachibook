package com.gachibook.member.admin;

import com.gachibook.booking.admin.AdminBookingQuery;
import com.gachibook.booking.admin.MemberBookingItem;
import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 운영자의 회원 조회 (011 FR-003)
 *
 * <p>012의 접근 기록을 같은 트랜잭션에 더할 수 있게 조회마다 메서드 하나로 끝내고 보는 운영자를 받는다(011 integration 3장).
 * 원본 이메일과 연락처는 상세에만 있다.
 */
@Service
@Transactional(readOnly = true)
public class AdminMemberService {

    private final AdminMemberQuery members;
    private final AdminBookingQuery bookings;

    public AdminMemberService(AdminMemberQuery members, AdminBookingQuery bookings) {
        this.members = members;
        this.bookings = bookings;
    }

    /** 회원 목록 */
    public PageResponse<AdminMemberItem> find(AdminMemberQuery.Condition condition, PageQuery page, long operatorId) {
        return members.find(condition, page);
    }

    /** 회원 상세 */
    public AdminMemberDetail get(long memberId, long operatorId) {
        return members.get(memberId);
    }

    /** 회원이 손님으로 한 예약. 신청 최신순이다 */
    public PageResponse<MemberBookingItem> findBookings(long memberId, PageQuery page) {
        members.requireExists(memberId);
        return bookings.findOfMember(memberId, page);
    }
}
