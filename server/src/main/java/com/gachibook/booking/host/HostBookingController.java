package com.gachibook.booking.host;

import com.gachibook.booking.core.BookingHistory;
import com.gachibook.booking.host.BookingBulkConfirmService.BulkConfirmResult;
import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.common.response.ApiResult;
import com.gachibook.common.security.AuthenticatedPrincipal;
import com.gachibook.host.profile.TextLength;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 호스트의 예약 관리 API (008 H-07, H-08, booking-api 2장) */
@RestController
@RequestMapping("/api/host/bookings")
public class HostBookingController {

    private static final String IDS_REQUIRED = "확정할 예약을 1~50건 골라 주세요.";

    public record PendingBookingCount(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "신청됨 건수") long count) {
    }

    public record BulkConfirmForm(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "겹친 ID는 하나로 본다")
            @NotNull(message = IDS_REQUIRED) @Size(min = 1, max = 50, message = IDS_REQUIRED)
            List<@NotNull(message = IDS_REQUIRED) Long> bookingIds) {
    }

    public record HostBookingReasonForm(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "손님에게 그대로 보인다")
            @TextLength(max = BookingHistory.REASON_MAX_LENGTH, message = "사유는 1~500자로 입력해 주세요.")
            String reason) {
    }

    private final HostBookingQuery query;
    private final HostBookingViewService views;
    private final HostBookingService service;
    private final BookingBulkConfirmService bulk;

    public HostBookingController(HostBookingQuery query, HostBookingViewService views, HostBookingService service,
            BookingBulkConfirmService bulk) {
        this.query = query;
        this.views = views;
        this.service = service;
        this.bulk = bulk;
    }

    /** 예약 목록 조회 */
    @GetMapping
    ApiResult<PageResponse<HostBookingItem>> getHostBookings(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @ParameterObject HostBookingQuery.Condition condition, @ParameterObject PageQuery page) {
        return ApiResult.ok(views.find(principal.id(), condition, page));
    }

    /** 처리 대기 건수 조회 */
    @GetMapping("/pending-count")
    ApiResult<PendingBookingCount> getPendingBookingCount(
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(new PendingBookingCount(query.countPending(principal.id())));
    }

    /** 목록의 조건에서 고를 프로그램과 일정 조회 */
    @GetMapping("/filter-options")
    ApiResult<BookingFilterOptions> getBookingFilterOptions(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @RequestParam(required = false) Long programId) {
        return ApiResult.ok(query.getFilterOptions(principal.id(), programId));
    }

    /** 예약 상세 조회 */
    @GetMapping("/{id}")
    ApiResult<HostBookingDetail> getHostBooking(@AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable long id) {
        return ApiResult.ok(views.get(principal.id(), id));
    }

    /** 여러 건 확정 */
    @PostMapping("/confirmations")
    ApiResult<BulkConfirmResult> confirmBookings(@AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody BulkConfirmForm form) {
        return ApiResult.ok(bulk.confirmAll(principal.id(), form.bookingIds()));
    }

    /** 신청 확정 */
    @PostMapping("/{id}/confirmation")
    ApiResult<HostBookingDetail> confirmBooking(@AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable long id) {
        service.confirm(principal.id(), id);
        return ApiResult.ok(views.get(principal.id(), id));
    }

    /** 신청 거절 */
    @PostMapping("/{id}/rejection")
    ApiResult<HostBookingDetail> rejectBooking(@AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable long id, @Valid @RequestBody HostBookingReasonForm form) {
        service.reject(principal.id(), id, form.reason());
        return ApiResult.ok(views.get(principal.id(), id));
    }

    /** 호스트의 예약 취소 */
    @PostMapping("/{id}/cancellation")
    ApiResult<HostBookingDetail> cancelHostBooking(@AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable long id, @Valid @RequestBody HostBookingReasonForm form) {
        service.cancel(principal.id(), id, form.reason());
        return ApiResult.ok(views.get(principal.id(), id));
    }

    /** 노쇼 표시 */
    @PostMapping("/{id}/no-show")
    ApiResult<HostBookingDetail> markBookingNoShow(@AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable long id) {
        service.markNoShow(principal.id(), id);
        return ApiResult.ok(views.get(principal.id(), id));
    }

    /** 노쇼 철회 */
    @PostMapping("/{id}/no-show-withdrawal")
    ApiResult<HostBookingDetail> withdrawBookingNoShow(@AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable long id) {
        service.withdrawNoShow(principal.id(), id);
        return ApiResult.ok(views.get(principal.id(), id));
    }
}
