package com.gachibook.home.banner;

import com.gachibook.image.UploadedImage;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/** 관리자가 보는 배너 (010 home-api 3장) */
public record AdminBanner(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UploadedImage image,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "이미지 설명 문구") String altText,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AdminBannerLink link,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant startsAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant endsAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int displayOrder,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) BannerStatus status,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "동시 수정 확인용") long version) {

    /** 연결 대상 */
    public record AdminBannerLink(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) BannerLinkType type,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"integer", "null"}, format = "int64",
                    description = "연결하지 않았거나 대상이 지워졌으면 null") Long id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                    description = "연결하지 않았거나 대상이 지워졌으면 null") String name,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "대상이 지금 손님에게 보이는지")
            boolean visible) {
    }
}
