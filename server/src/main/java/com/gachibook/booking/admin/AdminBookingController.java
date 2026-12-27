package com.gachibook.booking.admin;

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
import org.springframework.web.bind.annotation.RestController;

/** 운영자의 예약 조회 API (011 A-12, A-13, operations-api 3장) */
@RestController
@RequestMapping("/api/admin/bookings")
@BackofficeOnly
public class AdminBookingController {

    private final AdminBookingService service;

    public AdminBookingController(AdminBookingService service) {
        this.service = service;
    }

    /** 예약 목록 조회 */
    @GetMapping
    ApiResult<PageResponse<AdminBookingItem>> getAdminBookings(
            @ParameterObject AdminBookingQuery.Condition condition, @ParameterObject PageQuery page,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.find(condition, page, principal.id()));
    }

    /** 예약 상세 조회 */
    @GetMapping("/{id}")
    ApiResult<AdminBookingDetail> getAdminBooking(@PathVariable long id,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.get(id, principal.id()));
    }
}
