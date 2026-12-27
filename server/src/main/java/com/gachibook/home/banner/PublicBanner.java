package com.gachibook.home.banner;

import io.swagger.v3.oas.annotations.media.Schema;

/** 손님 홈의 배너 (010 home-api 1장) */
public record PublicBanner(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String imageUrl,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "이미지 설명 문구") String altText,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) PublicBannerLink link) {

    /** 누르면 갈 대상 */
    public record PublicBannerLink(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) BannerLinkType type,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"integer", "null"}, format = "int64",
                    description = "NONE이면 null") Long id) {
    }
}
