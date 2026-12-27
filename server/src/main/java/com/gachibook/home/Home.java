package com.gachibook.home;

import com.gachibook.home.banner.PublicBanner;
import com.gachibook.program.search.ProgramCard;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** 손님 홈 (010 home-api 1장) */
public record Home(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<PublicBanner> banners,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "추천 프로그램. 6개까지")
        List<ProgramCard> recommendedPrograms,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "곧 열리는 프로그램. 5개까지")
        List<ProgramCard> upcomingPrograms) {
}
