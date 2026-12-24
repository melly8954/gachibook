package com.gachibook.terms;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** 시행 예정 버전 수정 요청 (003 api 2장) */
public record TermsUpdateForm(
        @NotBlank(message = "본문을 입력해 주세요.")
        @Size(max = TermsVersion.BODY_MAX_LENGTH, message = "본문은 50,000자까지 쓸 수 있습니다.")
        String body,
        @NotNull(message = "시행일을 골라 주세요.") LocalDate effectiveDate,
        @NotNull(message = "화면에서 본 버전이 필요합니다.") Long version) {
}
