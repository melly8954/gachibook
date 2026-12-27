package com.gachibook.notice;

import com.gachibook.image.UploadedImage;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/** 호스트 센터에서 보는 공지 (010 home-api 2장) */
public record HostNotice(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String title,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean pinned,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant publishedAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "마크다운 원문") String body,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "본문의 image:<번호>가 가리키는 사진")
        List<UploadedImage> images,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) NoticeAudience audience) {
}
