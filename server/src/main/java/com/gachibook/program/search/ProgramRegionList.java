package com.gachibook.program.search;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** 고를 수 있는 지역 (007 program-search-api 4장) */
public record ProgramRegionList(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<Sido> items) {

    /** 시·도. 시·군·구가 없는 곳은 regions가 비어 있다 */
    public record Sido(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "시·도 코드 2자리")
            String sido,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<Region> regions) {
    }

    public record Region(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "시·군·구 코드 5자리")
            String regionCode,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name) {
    }
}
