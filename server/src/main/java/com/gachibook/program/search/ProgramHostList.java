package com.gachibook.program.search;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** 조건으로 걸 수 있는 호스트 (007 program-search-api 4장) */
public record ProgramHostList(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<HostName> items) {

    public record HostName(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "호스트 번호") long id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String activityName) {
    }
}
