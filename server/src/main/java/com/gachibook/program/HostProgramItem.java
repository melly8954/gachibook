package com.gachibook.program;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/** 운영자가 보는 호스트의 프로그램 목록의 항목 (006 A-07, program-api 4장) */
public record HostProgramItem(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String title,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ProgramDisplayStatus status,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant createdAt) {

    /** 저장된 프로그램에서 만들기 */
    public static HostProgramItem of(Program program) {
        return new HostProgramItem(program.getId(), program.getContent().getTitle(), program.getDisplayStatus(),
                program.getCreatedAt());
    }
}
