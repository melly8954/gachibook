package com.gachibook.operator.account;

import com.gachibook.common.security.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Set;

/** 운영자 계정 수정 요청. 이메일은 만든 뒤 바꿀 수 없어 받지 않는다 (002 FR-002) */
public record OperatorUpdateForm(
        @NotBlank(message = "이름을 입력해 주십시오.")
        @Size(max = OperatorAccount.NAME_MAX_LENGTH, message = "이름은 {max}자까지 쓸 수 있습니다.") String name,
        @NotEmpty(message = "역할을 하나 이상 골라 주십시오.") Set<Role> roles,
        @NotNull(message = "화면에서 본 버전이 필요합니다.") Long version) {

    public OperatorUpdateForm {
        name = name == null ? null : name.strip();
    }
}
