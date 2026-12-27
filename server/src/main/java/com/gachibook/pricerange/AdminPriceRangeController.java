package com.gachibook.pricerange;

import com.gachibook.common.persistence.OrderChange;
import com.gachibook.common.response.ApiResult;
import com.gachibook.common.security.AuthenticatedPrincipal;
import com.gachibook.common.security.CmsOnly;
import jakarta.validation.Valid;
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

/** 가격 구간 관리 API. 바꾼 뒤의 빈틈을 바로 알리게 늘 전체 목록을 돌려준다 (003 api 2장, A-25) */
@RestController
@RequestMapping("/api/admin/price-ranges")
@CmsOnly
public class AdminPriceRangeController {

    private final PriceRangeService service;

    public AdminPriceRangeController(PriceRangeService service) {
        this.service = service;
    }

    /** 전체와 빈틈 조회 */
    @GetMapping
    ApiResult<AdminPriceRangeList> getAdminPriceRanges() {
        return ApiResult.ok(service.getAll());
    }

    /** 맨 뒤에 추가 */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ApiResult<AdminPriceRangeList> createPriceRange(@Valid @RequestBody PriceRangeCreateForm form,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.create(form, principal.id()));
    }

    /** 하한과 상한 수정 */
    @PutMapping("/{id}")
    ApiResult<AdminPriceRangeList> updatePriceRange(@PathVariable long id,
            @Valid @RequestBody PriceRangeUpdateForm form,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.update(id, form, principal.id()));
    }

    /** 전체 순서 바꾸기 */
    @PutMapping("/order")
    ApiResult<AdminPriceRangeList> reorderPriceRanges(@Valid @RequestBody OrderChange change,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.reorder(change, principal.id()));
    }

    /** 삭제 */
    @DeleteMapping("/{id}")
    ApiResult<AdminPriceRangeList> deletePriceRange(@PathVariable long id, @RequestParam long version,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.delete(id, version, principal.id()));
    }
}
