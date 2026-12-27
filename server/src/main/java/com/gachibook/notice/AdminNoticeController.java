package com.gachibook.notice;

import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.common.response.ApiResult;
import com.gachibook.common.security.AuthenticatedPrincipal;
import com.gachibook.common.security.CmsOnly;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 공지 관리 API (010 A-18, A-19, home-api 3장) */
@RestController
@RequestMapping("/api/admin/notices")
@CmsOnly
public class AdminNoticeController {

    public record NoticeVisibilityForm(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
            @NotNull(message = "화면에서 본 버전이 필요합니다.") Long version) {
    }

    private final NoticeService service;
    private final NoticeQuery query;

    public AdminNoticeController(NoticeService service, NoticeQuery query) {
        this.service = service;
        this.query = query;
    }

    /** 공지 목록 조회 */
    @GetMapping
    ApiResult<PageResponse<AdminNoticeSummary>> getAdminNotices(@ParameterObject NoticeQuery.Condition condition,
            @ParameterObject PageQuery page) {
        return ApiResult.ok(query.findForAdmin(condition, page));
    }

    /** 공지 하나 조회 */
    @GetMapping("/{id}")
    ApiResult<AdminNotice> getAdminNotice(@PathVariable long id) {
        return ApiResult.ok(query.getForAdmin(id));
    }

    /** 등록 */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ApiResult<AdminNotice> createNotice(@Valid @RequestBody NoticeForm form,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.create(form, principal.id()));
    }

    /** 수정 */
    @PutMapping("/{id}")
    ApiResult<AdminNotice> updateNotice(@PathVariable long id, @Valid @RequestBody NoticeForm form,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.update(id, form, principal.id()));
    }

    /** 숨김 */
    @PostMapping("/{id}/hide")
    ApiResult<AdminNotice> hideNotice(@PathVariable long id, @Valid @RequestBody NoticeVisibilityForm form,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.hide(id, form.version(), principal.id()));
    }

    /** 다시 보이기 */
    @PostMapping("/{id}/show")
    ApiResult<AdminNotice> showNotice(@PathVariable long id, @Valid @RequestBody NoticeVisibilityForm form,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.show(id, form.version(), principal.id()));
    }

    /** 게시 전 공지의 삭제 */
    @DeleteMapping("/{id}")
    ApiResult<Void> deleteNotice(@PathVariable long id, @RequestParam long version,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        service.delete(id, version, principal.id());
        return ApiResult.ok();
    }
}
