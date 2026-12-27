package com.gachibook.program;

import com.gachibook.category.Category;
import com.gachibook.image.UploadedImage;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** 호스트가 보는 프로그램 상세 (006 program-api 1장). 작성 중에는 제목 말고는 비어 있을 수 있다 */
public record ProgramDetail(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ProgramDisplayStatus status,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                description = "손님에게 보이는지. 공개가 아니면 null. NO_UPCOMING_SCHEDULE은 상세만 보이는 상태다")
        GuestView guestVisibility,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) String operatorHiddenReason,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String title,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) String intro,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) ProgramCategory category,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) String roadAddress,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) String detailAddress,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) String zipCode,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) String sido,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                description = "시·군·구가 없는 지역(세종)이면 주소가 있어도 null")
        String sigungu,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "첫 번째가 대표 사진") List<UploadedImage> images,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"integer", "null"}, format = "int32")
        Integer price,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) ProgramType type,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) ProgramLevel level,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"integer", "null"}, format = "int32")
        Integer durationMinutes,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) String inclusions,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) String materials,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) ConfirmMode confirmMode,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"integer", "null"}, format = "int32")
        Integer maxPartySize,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"integer", "null"}, format = "int32")
        Integer bookingCloseHours,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "참이면 유형을 바꿀 수 없다")
        boolean hasSchedule,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED,
                description = "신청됨이나 확정됨 예약이 있는지. 참이면 장소와 소요 시간을 바꿀 수 없다")
        boolean hasActiveBooking,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long version) {

    /** 공개한 프로그램이 손님에게 보이는 정도 */
    public enum GuestView {
        VISIBLE, CATEGORY_HIDDEN, NO_UPCOMING_SCHEDULE
    }

    public record ProgramCategory(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean hidden) {
    }

    static ProgramDetail of(Program program, Category category, List<UploadedImage> images, GuestView guestView,
            boolean hasSchedule, boolean hasActiveBooking) {
        ProgramContent content = program.getContent();
        ProgramPlace place = program.getPlace();
        return new ProgramDetail(program.getId(), program.getDisplayStatus(), guestView,
                program.getOperatorHiddenReason(), content.getTitle(), content.getIntro(),
                category == null ? null
                        : new ProgramCategory(category.getId(), category.getName(), category.isHidden()),
                place == null ? null : place.getRoadAddress(), content.getDetailAddress(),
                place == null ? null : place.getZipCode(), place == null ? null : place.getSido(),
                place == null ? null : place.getSigungu(), images, content.getPrice(), content.getType(),
                content.getLevel(), content.getDurationMinutes(), content.getInclusions(), content.getMaterials(),
                content.getConfirmMode(), content.getMaxPartySize(), content.getBookingCloseHours(), hasSchedule,
                hasActiveBooking, program.getVersion());
    }
}
