package com.gachibook.category;

import com.gachibook.common.response.ApiResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** 손님의 카테고리 조회 API (003 api 1장) */
@RestController
public class CategoryController {

    private final CategoryService service;

    public CategoryController(CategoryService service) {
        this.service = service;
    }

    /** 숨기지 않은 카테고리를 표시 순서대로 조회 */
    @GetMapping("/api/categories")
    ApiResult<PublicCategoryList> getCategories() {
        return ApiResult.ok(service.getVisible());
    }
}
