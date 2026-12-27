package com.gachibook.booking.admin;

import com.gachibook.common.export.ExportResponse;
import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.common.response.ApiResult;
import com.gachibook.common.security.AuthenticatedPrincipal;
import com.gachibook.common.security.BackofficeOnly;
import com.gachibook.common.security.SuperAdminOnly;
import com.gachibook.host.profile.TextLength;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 운영자의 예약 조회 API (011 A-12, A-13, operations-api 3장) */
@RestController
@RequestMapping("/api/admin/bookings")
public class AdminBookingController {

    /** 원본을 내려받는 사유. 저장은 012의 접근 기록이 한다 */
    public record BookingExportForm(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
            @TextLength(max = 500, message = "내려받는 사유는 1~500자로 입력해 주십시오.") String reason) {
    }

    private final AdminBookingService service;
    private final BookingExportService exports;

    public AdminBookingController(AdminBookingService service, BookingExportService exports) {
        this.service = service;
        this.exports = exports;
    }

    /** 예약 목록 조회 */
    @GetMapping
    @BackofficeOnly
    ApiResult<PageResponse<AdminBookingItem>> getAdminBookings(
            @ParameterObject AdminBookingQuery.Condition condition, @ParameterObject PageQuery page,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.find(condition, page, principal.id()));
    }

    /** 가린 예약 파일 내려받기. 조건은 목록과 같다 */
    @PostMapping(value = "/exports", produces = ExportResponse.EXCEL)
    @BackofficeOnly
    ResponseEntity<Resource> exportAdminBookings(@ParameterObject AdminBookingQuery.Condition condition,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ExportResponse.of(exports.export(condition, principal.id()));
    }

    /** 원본 예약 파일 내려받기. 열기 비밀번호는 X-File-Password 헤더에 있다 */
    @PostMapping(value = "/original-exports", produces = ExportResponse.EXCEL)
    @SuperAdminOnly
    ResponseEntity<Resource> exportOriginalAdminBookings(@ParameterObject AdminBookingQuery.Condition condition,
            @Valid @RequestBody BookingExportForm form, @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ExportResponse.of(exports.exportOriginal(condition, form.reason().strip(), principal.id()));
    }

    /** 예약 상세 조회 */
    @GetMapping("/{id}")
    @BackofficeOnly
    ApiResult<AdminBookingDetail> getAdminBooking(@PathVariable long id,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.get(id, principal.id()));
    }
}
