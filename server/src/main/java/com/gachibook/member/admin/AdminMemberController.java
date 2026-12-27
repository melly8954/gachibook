package com.gachibook.member.admin;

import com.gachibook.booking.admin.MemberBookingItem;
import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.common.response.ApiResult;
import com.gachibook.common.security.AuthenticatedPrincipal;
import com.gachibook.common.security.BackofficeOnly;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 운영자의 회원 조회 API (011 A-08, A-09, operations-api 1장) */
@RestController
@RequestMapping("/api/admin/members")
@BackofficeOnly
public class AdminMemberController {

    private final AdminMemberService service;

    public AdminMemberController(AdminMemberService service) {
        this.service = service;
    }

    /** 회원 목록 조회 */
    @GetMapping
    ApiResult<PageResponse<AdminMemberItem>> getMembers(@ParameterObject AdminMemberQuery.Condition condition,
            @ParameterObject PageQuery page, @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.find(condition, page, principal.id()));
    }

    /** 회원 상세 조회 */
    @GetMapping("/{memberId}")
    ApiResult<AdminMemberDetail> getMember(@PathVariable long memberId,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.get(memberId, principal.id()));
    }

    /** 회원의 예약 이력 조회. 신청 최신순이다 */
    @GetMapping("/{memberId}/bookings")
    ApiResult<PageResponse<MemberBookingItem>> getBookingsOfMember(@PathVariable long memberId,
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
        return ApiResult.ok(service.findBookings(memberId, new PageQuery(page, size, null)));
    }
}
