package com.gachibook.host.suspension;

import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.common.response.ApiResult;
import com.gachibook.common.security.AuthenticatedPrincipal;
import com.gachibook.common.security.BackofficeOnly;
import com.gachibook.host.profile.TextLength;
import com.gachibook.program.HostProgramItem;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 호스트의 조회와 정지 API (005 A-06, A-07, host-api 3장, 006 program-api 4장)
 *
 * <p>처리 API는 내용을 돌려주지 않는다. 개인정보 원본을 주는 곳을 상세 조회로 좁혀 접근 기록(012 FR-002)이 빠지지 않게 한다.
 */
@RestController
@RequestMapping("/api/admin/hosts")
@BackofficeOnly
public class AdminHostController {

    public record HostSuspensionForm(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "호스트 센터에 그대로 보인다")
            @TextLength(max = HostSuspension.REASON_MAX_LENGTH, message = "정지 사유는 1~500자로 입력해 주십시오.")
            String reason) {
    }

    private final HostSuspensionService service;
    private final HostAdminQuery query;
    private final HostAdminViewService views;

    public AdminHostController(HostSuspensionService service, HostAdminQuery query,
            HostAdminViewService views) {
        this.service = service;
        this.query = query;
        this.views = views;
    }

    /** 호스트 목록 조회 */
    @GetMapping
    ApiResult<PageResponse<HostSummary>> getHosts(@ParameterObject HostAdminQuery.Condition condition,
            @ParameterObject PageQuery page, @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(views.find(condition, page, principal.id()));
    }

    /** 호스트 상세 조회 */
    @GetMapping("/{memberId}")
    ApiResult<HostDetail> getHost(@PathVariable long memberId,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(views.get(memberId, principal.id()));
    }

    /** 호스트의 프로그램 목록 조회. 등록일 최신순이다 */
    @GetMapping("/{memberId}/programs")
    ApiResult<PageResponse<HostProgramItem>> getProgramsOfHost(@PathVariable long memberId,
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
        return ApiResult.ok(query.findPrograms(memberId, new PageQuery(page, size, null)));
    }

    /** 활동 정지 */
    @PostMapping("/{memberId}/suspension")
    ApiResult<Void> suspendHost(@PathVariable long memberId, @Valid @RequestBody HostSuspensionForm form,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        service.suspend(memberId, form.reason(), principal.id());
        return ApiResult.ok(null);
    }

    /** 정지 해제 */
    @PostMapping("/{memberId}/suspension-release")
    ApiResult<Void> releaseHost(@PathVariable long memberId,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        service.release(memberId, principal.id());
        return ApiResult.ok(null);
    }
}
