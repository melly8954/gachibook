package com.gachibook.host.review;

import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.common.response.ApiResult;
import com.gachibook.common.security.AuthenticatedPrincipal;
import com.gachibook.common.security.BackofficeOnly;
import com.gachibook.host.profile.TextLength;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 입점 신청과 활동명 변경의 심사 API (005 A-04, A-05, host-api 3장)
 *
 * <p>처리 API는 내용을 돌려주지 않는다. 개인정보 원본을 주는 곳을 상세 조회로 좁혀 접근 기록(012 FR-002)이 빠지지 않게 한다.
 */
@RestController
@RequestMapping("/api/admin/host-reviews")
@BackofficeOnly
public class AdminHostReviewController {

    private static final String VERSION_REQUIRED = "화면에서 본 버전이 필요합니다.";

    public record PendingCount(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long count) {
    }

    public record HostReviewApprovalForm(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull(message = VERSION_REQUIRED) Long version) {
    }

    public record HostReviewRejectionForm(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull(message = VERSION_REQUIRED) Long version,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
            @TextLength(max = HostReview.REASON_MAX_LENGTH, message = "반려 사유는 1~500자로 입력해 주십시오.")
            String reason) {
    }

    private final HostReviewService service;
    private final HostReviewQuery query;
    private final HostReviewViewService views;

    public AdminHostReviewController(HostReviewService service, HostReviewQuery query,
            HostReviewViewService views) {
        this.service = service;
        this.query = query;
        this.views = views;
    }

    /** 심사 목록 조회. 상태를 생략하면 심사 중만 준다 */
    @GetMapping
    ApiResult<PageResponse<HostReviewSummary>> getHostReviews(@ParameterObject HostReviewQuery.Condition condition,
            @ParameterObject PageQuery page) {
        return ApiResult.ok(query.find(condition, page));
    }

    /** 심사 대기 건수 조회 */
    @GetMapping("/pending-count")
    ApiResult<PendingCount> getPendingHostReviewCount() {
        return ApiResult.ok(new PendingCount(query.countPending()));
    }

    /** 심사 상세 조회 */
    @GetMapping("/{id}")
    ApiResult<HostReviewDetail> getHostReview(@PathVariable long id,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(views.get(id, principal.id()));
    }

    /** 승인 */
    @PostMapping("/{id}/approval")
    ApiResult<Void> approveHostReview(@PathVariable long id, @Valid @RequestBody HostReviewApprovalForm form,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        service.approve(id, form.version(), principal.id());
        return ApiResult.ok(null);
    }

    /** 반려 */
    @PostMapping("/{id}/rejection")
    ApiResult<Void> rejectHostReview(@PathVariable long id, @Valid @RequestBody HostReviewRejectionForm form,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        service.reject(id, form.version(), form.reason(), principal.id());
        return ApiResult.ok(null);
    }
}
