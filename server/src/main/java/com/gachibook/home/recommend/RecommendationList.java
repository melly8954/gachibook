package com.gachibook.home.recommend;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/** 추천 프로그램 전체. 보이는 순서다 (010 home-api 3장) */
public record RecommendationList(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<Recommendation> items) {

    /** 추천 한 줄 */
    public record Recommendation(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) RecommendationProgram program,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant startsAt,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant endsAt,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) RecommendationStatus status,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "동시 수정 확인용") long version) {
    }

    /** 추천한 프로그램 */
    public record RecommendationProgram(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String title,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                    description = "호스트의 개인정보를 지웠으면 null") String hostActivityName) {
    }
}
