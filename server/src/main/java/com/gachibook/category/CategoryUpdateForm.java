package com.gachibook.category;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 카테고리 수정 요청. 이름은 앞뒤 공백을 지운 뒤 확인한다 (003 data-model 1장) */
public record CategoryUpdateForm(
        @NotBlank(message = "이름을 입력해 주세요.")
        @Size(max = Category.NAME_MAX_LENGTH, message = "이름은 {max}자까지 쓸 수 있습니다.")
        String name,
        @NotNull(message = "아이콘을 골라 주세요.") CategoryIcon icon,
        @NotNull(message = "숨김 여부가 필요합니다.") Boolean hidden,
        @NotNull(message = "화면에서 본 버전이 필요합니다.") Long version) {

    public CategoryUpdateForm {
        name = name == null ? null : name.strip();
    }
}
