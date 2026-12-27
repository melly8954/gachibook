package com.gachibook.notice;

import com.gachibook.common.validation.MaxCharacters;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.text.Normalizer;
import java.time.Instant;

/** 공지 저장 요청 (010 home-api 3장). 제목은 앞뒤 공백을 빼고 NFC로 바꾼 값이다 (010 research R4, R10) */
public record NoticeForm(
        @NotBlank(message = "제목을 입력해 주세요.")
        @MaxCharacters(value = Notice.TITLE_MAX_LENGTH, message = "제목은 100자까지 쓸 수 있습니다.")
        String title,
        @NotBlank(message = "본문을 입력해 주세요.")
        @MaxCharacters(value = Notice.BODY_MAX_LENGTH, message = "본문은 50,000자까지 쓸 수 있습니다.")
        String body,
        @NotNull(message = "대상을 골라 주세요.") NoticeAudience audience,
        @NotNull(message = "상단 고정 여부를 골라 주세요.") Boolean pinned,
        @NotNull(message = "운영 안내 여부를 골라 주세요.") Boolean operational,
        @Schema(types = {"object", "null"}, description = "게시 방법. 게시한 공지와 숨긴 공지를 고칠 때는 null")
        @Valid Publish publish,
        @Schema(types = {"integer", "null"}, format = "int64", description = "화면에서 본 버전. 수정할 때만 쓰고 그때는 필요하다")
        Long version) {

    /** 게시 방법의 종류 */
    public enum PublishMode {
        DRAFT,
        NOW,
        SCHEDULED
    }

    /** 게시 전 공지의 게시 방법 */
    public record Publish(
            @NotNull(message = "게시 방법을 골라 주세요.") PublishMode mode,
            @Schema(types = {"string", "null"}, format = "date-time", description = "게시 예약일 때의 게시 시각")
            Instant at) {
    }

    public NoticeForm {
        title = title == null ? null : Normalizer.normalize(title, Normalizer.Form.NFC).strip();
    }
}
