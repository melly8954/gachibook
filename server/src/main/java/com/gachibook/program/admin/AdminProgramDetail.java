package com.gachibook.program.admin;

import com.gachibook.image.UploadedImage;
import com.gachibook.program.ConfirmMode;
import com.gachibook.program.Program;
import com.gachibook.program.ProgramDetail;
import com.gachibook.program.ProgramDetail.GuestView;
import com.gachibook.program.ProgramDetail.ProgramCategory;
import com.gachibook.program.ProgramDisplayStatus;
import com.gachibook.program.ProgramLevel;
import com.gachibook.program.ProgramType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/** 운영자가 보는 프로그램 상세. 호스트가 보는 내용에 호스트와 처리할 것을 더한다 (011 A-11, operations-api 2장) */
public record AdminProgramDetail(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ProgramDisplayStatus status,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) GuestView guestVisibility,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) String operatorHiddenReason,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String title,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) String intro,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) ProgramCategory category,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) String roadAddress,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) String detailAddress,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) String zipCode,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) String sido,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) String sigungu,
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
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean hasSchedule,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean hasActiveBooking,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long hostMemberId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                description = "탈퇴한 회원이면 null") String hostActivityName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant createdAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}, format = "date-time")
        Instant deletedAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "지금 할 수 있는 처리")
        List<Action> availableActions) {

    @Schema(name = "AdminProgramAction")
    public enum Action {
        HIDE, RELEASE
    }

    static AdminProgramDetail of(Program program, ProgramDetail detail, String hostActivityName) {
        return new AdminProgramDetail(
                detail.id(), detail.status(), detail.guestVisibility(), detail.operatorHiddenReason(), detail.title(),
                detail.intro(), detail.category(), detail.roadAddress(), detail.detailAddress(), detail.zipCode(),
                detail.sido(), detail.sigungu(), detail.images(), detail.price(), detail.type(), detail.level(),
                detail.durationMinutes(), detail.inclusions(), detail.materials(), detail.confirmMode(),
                detail.maxPartySize(), detail.bookingCloseHours(), detail.hasSchedule(), detail.hasActiveBooking(),
                program.getHostMemberId(), hostActivityName, program.getCreatedAt(), program.getDeletedAt(),
                actionsOf(program));
    }

    private static List<Action> actionsOf(Program program) {
        if (program.isHidable()) {
            return List.of(Action.HIDE);
        }
        return program.isHidingReleasable() ? List.of(Action.RELEASE) : List.of();
    }
}
