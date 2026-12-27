package com.gachibook.program.admin;

import com.gachibook.program.Program;
import com.gachibook.program.ProgramDetail.GuestView;
import com.gachibook.program.ProgramDisplayStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/** 운영자의 프로그램 목록의 행 (011 A-10, operations-api 2장) */
public record AdminProgramItem(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String title,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) String coverImageUrl,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long hostMemberId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                description = "탈퇴한 회원이면 null") String hostActivityName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) String categoryName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean categoryHidden,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ProgramDisplayStatus status,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                description = "손님에게 보이는지. 공개가 아니면 null") GuestView guestVisibility,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant createdAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}, format = "date-time")
        Instant deletedAt) {

    static AdminProgramItem of(Program program, String coverImageUrl, String hostActivityName, String categoryName,
            boolean categoryHidden, GuestView guestVisibility) {
        return new AdminProgramItem(program.getId(), program.getContent().getTitle(), coverImageUrl,
                program.getHostMemberId(), hostActivityName, categoryName, categoryHidden, program.getDisplayStatus(),
                guestVisibility, program.getCreatedAt(), program.getDeletedAt());
    }
}
