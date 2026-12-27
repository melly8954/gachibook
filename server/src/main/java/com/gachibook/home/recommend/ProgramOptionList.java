package com.gachibook.home.recommend;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** 배너와 추천에 고를 수 있는 프로그램 (010 home-api 3장) */
public record ProgramOptionList(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<ProgramOption> items) {

    /** 고를 프로그램 하나 */
    public record ProgramOption(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String title,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) String hostActivityName,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "손님이 지금 상세를 볼 수 있는지")
            boolean visible) {
    }
}
