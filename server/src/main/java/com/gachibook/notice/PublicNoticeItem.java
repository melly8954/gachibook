package com.gachibook.notice;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/** 손님 목록의 공지 (010 home-api 1장) */
public record PublicNoticeItem(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String title,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean pinned,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant publishedAt) {
}
