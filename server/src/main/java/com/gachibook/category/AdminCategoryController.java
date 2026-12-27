package com.gachibook.category;

import com.gachibook.category.AdminCategoryList.AdminCategory;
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

/** 카테고리 관리 API (003 api 2장, A-14) */
@RestController
@RequestMapping("/api/admin/categories")
@CmsOnly
public class AdminCategoryController {

    private final CategoryService service;

    public AdminCategoryController(CategoryService service) {
        this.service = service;
    }

    /** 숨긴 것을 포함한 전체 조회 */
    @GetMapping
    ApiResult<AdminCategoryList> getAdminCategories() {
        return ApiResult.ok(service.getAll());
    }

    /** 맨 뒤에 추가 */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ApiResult<AdminCategory> createCategory(@Valid @RequestBody CategoryCreateForm form,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.create(form, principal.id()));
    }

    /** 이름, 아이콘, 숨김 수정 */
    @PutMapping("/{id}")
    ApiResult<AdminCategory> updateCategory(@PathVariable long id, @Valid @RequestBody CategoryUpdateForm form,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.update(id, form, principal.id()));
    }

    /** 전체 순서 바꾸기 */
    @PutMapping("/order")
    ApiResult<AdminCategoryList> reorderCategories(@Valid @RequestBody OrderChange change,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.reorder(change, principal.id()));
    }

    /** 삭제 */
    @DeleteMapping("/{id}")
    ApiResult<Void> deleteCategory(@PathVariable long id, @RequestParam long version,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        service.delete(id, version, principal.id());
        return ApiResult.ok();
    }
}
