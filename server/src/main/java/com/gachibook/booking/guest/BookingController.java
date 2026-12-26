package com.gachibook.booking.guest;

import com.gachibook.common.paging.CursorResponse;
import com.gachibook.common.response.ApiResult;
import com.gachibook.common.security.AuthenticatedPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 손님의 예약 API (008 C-04~C-06, booking-api 1장) */
@RestController
public class BookingController {

    private final BookingRequestService requests;
    private final BookingChangeService changes;
    private final MyBookingQuery query;

    public BookingController(BookingRequestService requests, BookingChangeService changes, MyBookingQuery query) {
        this.requests = requests;
        this.changes = changes;
        this.query = query;
    }

    /** 예약 신청 화면의 내용 조회 */
    @GetMapping("/api/booking-form")
    ApiResult<BookingFormView> getBookingForm(@AuthenticationPrincipal AuthenticatedPrincipal principal,
            @RequestParam long scheduleId) {
        return ApiResult.ok(requests.getForm(principal.id(), scheduleId));
    }

    /** 예약 신청 */
    @PostMapping("/api/bookings")
    @ResponseStatus(HttpStatus.CREATED)
    ApiResult<MyBookingDetail> requestBooking(@AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody BookingRequestForm form) {
        return ApiResult.ok(query.get(principal.id(), requests.request(principal.id(), form)));
    }

    /** 내 예약 목록 조회. 정렬은 탭마다 정해져 있다 */
    @GetMapping("/api/bookings")
    ApiResult<CursorResponse<MyBookingItem>> getMyBookings(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @RequestParam(defaultValue = "UPCOMING") MyBookingQuery.Tab tab,
            @RequestParam(required = false) String cursor) {
        return ApiResult.ok(query.find(principal.id(), tab, cursor));
    }

    /** 내 예약 상세 조회 */
    @GetMapping("/api/bookings/{id}")
    ApiResult<MyBookingDetail> getMyBooking(@AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable long id) {
        return ApiResult.ok(query.get(principal.id(), id));
    }

    /** 내 예약 취소 */
    @PostMapping("/api/bookings/{id}/cancellation")
    ApiResult<MyBookingDetail> cancelMyBooking(@AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable long id, @Valid @RequestBody BookingCancelForm form) {
        changes.cancel(principal.id(), id, form);
        return ApiResult.ok(query.get(principal.id(), id));
    }

    /** 내 예약의 인원 줄이기 */
    @PutMapping("/api/bookings/{id}/people")
    ApiResult<MyBookingDetail> reduceMyBookingPeople(@AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable long id, @Valid @RequestBody BookingPeopleForm form) {
        changes.reducePeople(principal.id(), id, form);
        return ApiResult.ok(query.get(principal.id(), id));
    }
}
