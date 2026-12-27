package com.gachibook.home.banner;

import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.common.response.ApiResult;
import com.gachibook.common.security.AuthenticatedPrincipal;
import com.gachibook.common.security.CmsOnly;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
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

/** 배너 관리 API (010 A-15, A-16, home-api 3장) */
@RestController
@RequestMapping("/api/admin/banners")
@CmsOnly
public class AdminBannerController {

    public record NextBannerOrder(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int displayOrder) {
    }

    private final BannerService service;
    private final BannerQuery query;

    public AdminBannerController(BannerService service, BannerQuery query) {
        this.service = service;
        this.query = query;
    }

    /** 배너 목록 조회 */
    @GetMapping
    ApiResult<PageResponse<AdminBanner>> getAdminBanners(@ParameterObject PageQuery page) {
        return ApiResult.ok(query.findForAdmin(page));
    }

    /** 배너 하나 조회 */
    @GetMapping("/{id}")
    ApiResult<AdminBanner> getAdminBanner(@PathVariable long id) {
        return ApiResult.ok(query.getForAdmin(id));
    }

    /** 등록 양식의 처음 순서 값 조회 */
    @GetMapping("/next-order")
    ApiResult<NextBannerOrder> getNextBannerOrder() {
        return ApiResult.ok(new NextBannerOrder(query.getNextDisplayOrder()));
    }

    /** 등록 */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ApiResult<AdminBanner> createBanner(@Valid @RequestBody BannerForm form,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.create(form, principal.id()));
    }

    /** 수정 */
    @PutMapping("/{id}")
    ApiResult<AdminBanner> updateBanner(@PathVariable long id, @Valid @RequestBody BannerForm form,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.update(id, form, principal.id()));
    }

    /** 삭제 */
    @DeleteMapping("/{id}")
    ApiResult<Void> deleteBanner(@PathVariable long id, @RequestParam long version,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        service.delete(id, version, principal.id());
        return ApiResult.ok();
    }
}
