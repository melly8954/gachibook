package com.gachibook.pricerange;

import com.gachibook.common.persistence.OrderChange;
import com.gachibook.common.response.ApiResult;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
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
// 002 FR-001: CMS 메뉴는 최고 관리자와 콘텐츠 담당만 사용
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'CONTENT')")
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
    ApiResult<AdminPriceRangeList> createPriceRange(@Valid @RequestBody PriceRangeCreateForm form) {
        return ApiResult.ok(service.create(form));
    }

    /** 하한과 상한 수정 */
    @PutMapping("/{id}")
    ApiResult<AdminPriceRangeList> updatePriceRange(@PathVariable long id,
            @Valid @RequestBody PriceRangeUpdateForm form) {
        return ApiResult.ok(service.update(id, form));
    }

    /** 전체 순서 바꾸기 */
    @PutMapping("/order")
    ApiResult<AdminPriceRangeList> reorderPriceRanges(@Valid @RequestBody OrderChange change) {
        return ApiResult.ok(service.reorder(change));
    }

    /** 삭제 */
    @DeleteMapping("/{id}")
    ApiResult<AdminPriceRangeList> deletePriceRange(@PathVariable long id, @RequestParam long version) {
        return ApiResult.ok(service.delete(id, version));
    }
}
