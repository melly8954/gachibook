package com.gachibook.category;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** 숨긴 것을 포함한 전체 카테고리 응답 (003 api 2장) */
public record AdminCategoryList(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<AdminCategory> items) {

    static AdminCategoryList from(List<Category> categories) {
        return new AdminCategoryList(categories.stream().map(AdminCategory::from).toList());
    }

    public record AdminCategory(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) CategoryIcon icon,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean hidden,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long version) {

        static AdminCategory from(Category category) {
            return new AdminCategory(category.getId(), category.getName(), category.getIcon(), category.isHidden(),
                    category.getVersion());
        }
    }
}
