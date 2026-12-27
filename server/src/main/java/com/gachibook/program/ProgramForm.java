package com.gachibook.program;

import com.gachibook.common.validation.MaxCharacters;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.hibernate.validator.constraints.UniqueElements;

/**
 * 프로그램 저장 요청 (006 program-api 1장). 글은 앞뒤 공백을 빼고, 남는 것이 없으면 비운 것으로 본다
 *
 * <p>작성 중에는 제목만 있으면 된다. 공개에 필요한 항목은 {@link ProgramRequirements}가 확인한다.
 */
public record ProgramForm(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "제목을 입력해 주세요.")
        @MaxCharacters(value = ProgramContent.TITLE_MAX_LENGTH, message = "제목은 60자까지 쓸 수 있어요.") String title,
        @Schema(types = {"string", "null"})
        @MaxCharacters(value = ProgramContent.INTRO_MAX_LENGTH, message = "소개는 3,000자까지 쓸 수 있어요.") String intro,
        @Schema(types = {"integer", "null"}, format = "int64") Long categoryId,
        @Schema(types = {"string", "null"}, description = "주소 검색에서 고른 도로명주소")
        @MaxCharacters(value = ProgramPlace.ROAD_ADDRESS_MAX_LENGTH, message = "주소를 다시 검색해 골라 주세요.")
        String roadAddress,
        @Schema(types = {"string", "null"})
        @MaxCharacters(value = ProgramContent.DETAIL_ADDRESS_MAX_LENGTH, message = "상세 주소는 100자까지 쓸 수 있어요.")
        String detailAddress,
        @Schema(types = {"array", "null"}, description = "보이는 순서. 첫 번째가 대표 사진이다")
        @Size(max = MAX_IMAGES, message = "사진은 {max}장까지 올릴 수 있어요.")
        @UniqueElements(message = "같은 사진은 한 번만 넣을 수 있어요.")
        List<@NotNull(message = "사진을 다시 골라 주세요.") Long> imageIds,
        @Schema(types = {"integer", "null"}, format = "int32", description = "1인당 가격(원)")
        @Min(value = 0, message = "가격은 0원 이상이어야 해요.") Integer price,
        @Schema(types = {"string", "null"}) ProgramType type,
        @Schema(types = {"string", "null"}) ProgramLevel level,
        @Schema(types = {"integer", "null"}, format = "int32", description = "회차당 소요 시간(분)")
        @Min(value = 1, message = DURATION_RANGE) @Max(value = 1440, message = DURATION_RANGE) Integer durationMinutes,
        @Schema(types = {"string", "null"})
        @MaxCharacters(value = ProgramContent.SUPPLIES_MAX_LENGTH, message = "포함 사항은 1,000자까지 쓸 수 있어요.")
        String inclusions,
        @Schema(types = {"string", "null"})
        @MaxCharacters(value = ProgramContent.SUPPLIES_MAX_LENGTH, message = "준비물은 1,000자까지 쓸 수 있어요.")
        String materials,
        @Schema(types = {"string", "null"}) ConfirmMode confirmMode,
        @Schema(types = {"integer", "null"}, format = "int32", description = "등록할 때 비우면 4")
        @Min(value = 1, message = "최대 인원은 1명 이상이어야 해요.") Integer maxPartySize,
        @Schema(types = {"integer", "null"}, format = "int32", description = "첫 회차 시작 몇 시간 전에 마감할지. 등록할 때 비우면 3")
        @Min(value = 0, message = CLOSE_RANGE) @Max(value = 168, message = CLOSE_RANGE) Integer bookingCloseHours,
        @Schema(types = {"integer", "null"}, format = "int64", description = "화면에서 본 버전. 수정할 때만 쓰고 그때는 필요하다")
        Long version) {

    static final int MAX_IMAGES = 10;

    private static final String DURATION_RANGE = "소요 시간은 1~1440분(24시간)으로 입력해 주세요.";
    private static final String CLOSE_RANGE = "예약 마감은 0~168시간(7일) 전으로 입력해 주세요.";

    // 006 FR-009, FR-012: 등록할 때의 처음 값
    private static final int DEFAULT_MAX_PARTY_SIZE = 4;
    private static final int DEFAULT_BOOKING_CLOSE_HOURS = 3;

    public ProgramForm {
        title = strip(title);
        intro = strip(intro);
        roadAddress = strip(roadAddress);
        detailAddress = strip(detailAddress);
        inclusions = strip(inclusions);
        materials = strip(materials);
        imageIds = imageIds == null ? List.of() : imageIds;
    }

    private static String strip(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    ProgramContent toContent() {
        return content(maxPartySize, bookingCloseHours);
    }

    /** 등록할 내용. 비어 있는 최대 인원과 예약 마감에 처음 값을 넣는다 */
    ProgramContent toNewContent() {
        return content(maxPartySize == null ? DEFAULT_MAX_PARTY_SIZE : maxPartySize,
                bookingCloseHours == null ? DEFAULT_BOOKING_CLOSE_HOURS : bookingCloseHours);
    }

    private ProgramContent content(Integer maxPartySize, Integer bookingCloseHours) {
        return new ProgramContent(title, intro, categoryId, detailAddress, price, type, level, durationMinutes,
                inclusions, materials, confirmMode, maxPartySize, bookingCloseHours);
    }
}
