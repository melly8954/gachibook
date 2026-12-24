package com.gachibook.category;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** 손님에게 보이는 카테고리 응답 (003 api 1장) */
public record PublicCategoryList(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<PublicCategory> items) {

    static PublicCategoryList from(List<Category> categories) {
        return new PublicCategoryList(categories.stream()
                .map(category -> new PublicCategory(category.getId(), category.getName(), category.getIcon()))
                .toList());
    }

    public record PublicCategory(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) CategoryIcon icon) {
    }
}
