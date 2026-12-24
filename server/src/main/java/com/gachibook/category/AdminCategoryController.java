package com.gachibook.category;

import com.gachibook.category.AdminCategoryList.AdminCategory;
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

/** 카테고리 관리 API (003 api 2장, A-14) */
@RestController
@RequestMapping("/api/admin/categories")
// 002 FR-001: CMS 메뉴는 최고 관리자와 콘텐츠 담당만 사용
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'CONTENT')")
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
    ApiResult<AdminCategory> createCategory(@Valid @RequestBody CategoryCreateForm form) {
        return ApiResult.ok(service.create(form));
    }

    /** 이름, 아이콘, 숨김 수정 */
    @PutMapping("/{id}")
    ApiResult<AdminCategory> updateCategory(@PathVariable long id, @Valid @RequestBody CategoryUpdateForm form) {
        return ApiResult.ok(service.update(id, form));
    }

    /** 전체 순서 바꾸기 */
    @PutMapping("/order")
    ApiResult<AdminCategoryList> reorderCategories(@Valid @RequestBody OrderChange change) {
        return ApiResult.ok(service.reorder(change));
    }

    /** 삭제 */
    @DeleteMapping("/{id}")
    ApiResult<Void> deleteCategory(@PathVariable long id, @RequestParam long version) {
        service.delete(id, version);
        return ApiResult.ok();
    }
}
