package com.gachibook.category;

import com.gachibook.program.CategoryUsage.Count;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.Map;

/** 숨긴 것을 포함한 전체 카테고리 응답 (003 api 2장) */
public record AdminCategoryList(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<AdminCategory> items) {

    static AdminCategoryList from(List<Category> categories, Map<Long, Count> usage) {
        return new AdminCategoryList(categories.stream()
                .map(category -> AdminCategory.from(category, usage.getOrDefault(category.getId(), Count.NONE))).toList());
    }

    public record AdminCategory(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) CategoryIcon icon,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean hidden,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long version,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "쓰는 프로그램 수. 삭제한 것은 뺀다")
            long programCount,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "그중 공개한 프로그램 수")
            long publicProgramCount) {

        static AdminCategory from(Category category, Count usage) {
            return new AdminCategory(category.getId(), category.getName(), category.getIcon(), category.isHidden(),
                    category.getVersion(), usage.programs(), usage.published());
        }
    }
}
