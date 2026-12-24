package com.gachibook.operator.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/** 본인의 비밀번호 변경 요청. 로그인 단계와 내 계정이 함께 쓴다 (002 operator-api 1·2장) */
public record PasswordChangeForm(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "현재 비밀번호를 입력해 주십시오.") String currentPassword,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "새 비밀번호를 입력해 주십시오.") String newPassword) {

    // 비밀번호가 로그에 남지 않게 함 (012 FR-005)
    @Override
    public String toString() {
        return "PasswordChangeForm[가림]";
    }
}
