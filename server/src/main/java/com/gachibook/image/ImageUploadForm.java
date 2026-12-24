package com.gachibook.image;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.multipart.MultipartFile;

/** 사진 올리기 요청 (001 api-common 5장) */
public record ImageUploadForm(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull(message = "사진을 골라 주세요.") MultipartFile file,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull(message = "사진의 용도가 필요해요.") ImagePurpose purpose) {
}
