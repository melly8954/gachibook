package com.gachibook.notice;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/** 호스트 센터 목록의 공지 (010 home-api 2장) */
public record HostNoticeItem(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String title,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean pinned,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant publishedAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) NoticeAudience audience) {
}
