package com.gachibook.image;

import io.swagger.v3.oas.annotations.media.Schema;

/** 사진 올리기 응답 (001 api-common 5장) */
public record UploadedImage(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long imageId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "절대 주소") String url,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "방향을 반영한 뒤의 가로 픽셀") int width,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "방향을 반영한 뒤의 세로 픽셀") int height) {
}
