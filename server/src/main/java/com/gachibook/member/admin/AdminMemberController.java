package com.gachibook.member.admin;

import com.gachibook.booking.admin.MemberBookingItem;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 운영자의 회원 조회 API (011 A-08, A-09, operations-api 1장) */
@RestController
@RequestMapping("/api/admin/members")
public class AdminMemberController {

    /** 원본을 내려받는 사유. 저장은 012의 접근 기록이 한다 */
    public record MemberExportForm(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
            @TextLength(max = 500, message = "내려받는 사유는 1~500자로 입력해 주십시오.") String reason) {
    }

    private final AdminMemberService service;
    private final MemberExportService exports;

    public AdminMemberController(AdminMemberService service, MemberExportService exports) {
        this.service = service;
        this.exports = exports;
    }

    /** 회원 목록 조회 */
    @GetMapping
    @BackofficeOnly
    ApiResult<PageResponse<AdminMemberItem>> getMembers(@ParameterObject AdminMemberQuery.Condition condition,
            @ParameterObject PageQuery page, @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.find(condition, page, principal.id()));
    }

    /** 가린 회원 파일 내려받기. 조건은 목록과 같다 */
    @PostMapping(value = "/exports", produces = ExportResponse.EXCEL)
    @BackofficeOnly
    ResponseEntity<Resource> exportMembers(@ParameterObject AdminMemberQuery.Condition condition,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ExportResponse.of(exports.export(condition, principal.id()));
    }

    /** 원본 회원 파일 내려받기. 열기 비밀번호는 X-File-Password 헤더에 있다 */
    @PostMapping(value = "/original-exports", produces = ExportResponse.EXCEL)
    @SuperAdminOnly
    ResponseEntity<Resource> exportOriginalMembers(@ParameterObject AdminMemberQuery.Condition condition,
            @Valid @RequestBody MemberExportForm form, @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ExportResponse.of(exports.exportOriginal(condition, form.reason().strip(), principal.id()));
    }

    /** 회원 상세 조회 */
    @GetMapping("/{memberId}")
    @BackofficeOnly
    ApiResult<AdminMemberDetail> getMember(@PathVariable long memberId,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.get(memberId, principal.id()));
    }

    /** 회원의 예약 이력 조회. 신청 최신순이다 */
    @GetMapping("/{memberId}/bookings")
    @BackofficeOnly
    ApiResult<PageResponse<MemberBookingItem>> getBookingsOfMember(@PathVariable long memberId,
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
        return ApiResult.ok(service.findBookings(memberId, new PageQuery(page, size, null)));
    }
}
