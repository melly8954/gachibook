package com.gachibook.terms;

import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.common.response.ApiResult;
import com.gachibook.common.security.AuthenticatedPrincipal;
import com.gachibook.common.security.CmsOnly;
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

/** 약관 관리 API (003 api 2장, A-20~A-22) */
@RestController
@RequestMapping("/api/admin/terms")
@CmsOnly
public class AdminTermsController {

    private final TermsService service;

    public AdminTermsController(TermsService service) {
        this.service = service;
    }

    /** 한 종류의 버전 목록 조회 */
    @GetMapping
    ApiResult<PageResponse<AdminTermsSummary>> getAdminTermsPage(@RequestParam TermsType type,
            @ParameterObject PageQuery query) {
        return ApiResult.ok(service.getPage(type, query));
    }

    /** 버전 하나 조회 */
    @GetMapping("/{id}")
    ApiResult<AdminTermsVersion> getAdminTerms(@PathVariable long id) {
        return ApiResult.ok(service.get(id));
    }

    /** 새 버전 등록 */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ApiResult<AdminTermsVersion> createTerms(@Valid @RequestBody TermsCreateForm form,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.create(form, principal.id()));
    }

    /** 시행 예정 버전 수정 */
    @PutMapping("/{id}")
    ApiResult<AdminTermsVersion> updateTerms(@PathVariable long id, @Valid @RequestBody TermsUpdateForm form,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.update(id, form, principal.id()));
    }

    /** 시행 예정 버전 삭제 */
    @DeleteMapping("/{id}")
    ApiResult<Void> deleteTerms(@PathVariable long id, @RequestParam long version,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        service.delete(id, version, principal.id());
        return ApiResult.ok();
    }
}
