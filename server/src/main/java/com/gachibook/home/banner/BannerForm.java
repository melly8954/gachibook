package com.gachibook.home.banner;

import com.gachibook.common.validation.MaxCharacters;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

/** 배너 저장 요청 (010 home-api 3장, research R10) */
public record BannerForm(
        @NotNull(message = "이미지를 올려 주십시오.") Long imageId,
        @NotBlank(message = "이미지 설명을 입력해 주십시오.")
        @MaxCharacters(value = Banner.ALT_TEXT_MAX_LENGTH, message = "이미지 설명은 100자까지 쓸 수 있습니다.")
        String altText,
        @NotNull(message = "연결 대상의 종류를 골라 주십시오.") BannerLinkType linkType,
        @Schema(types = {"integer", "null"}, format = "int64",
                description = "연결 대상의 번호. 연결하지 않거나, 대상이 지워진 배너를 그대로 둘 때는 null")
        Long linkId,
        @NotNull(message = "노출 시작을 입력해 주십시오.") Instant startsAt,
        @NotNull(message = "노출 끝을 입력해 주십시오.") Instant endsAt,
        @NotNull(message = "순서를 입력해 주십시오.")
        @Min(value = 1, message = "순서는 1부터 9999까지 쓸 수 있습니다.")
        @Max(value = Banner.LAST_DISPLAY_ORDER, message = "순서는 1부터 9999까지 쓸 수 있습니다.")
        Integer displayOrder,
        @Schema(types = {"integer", "null"}, format = "int64", description = "화면에서 본 버전. 수정할 때만 쓰고 그때는 필요하다")
        Long version) {

    public BannerForm {
        altText = altText == null ? null : altText.strip();
    }
}
