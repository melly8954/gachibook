package com.gachibook.home.recommend;

import jakarta.validation.constraints.NotNull;
import java.time.Instant;

/** 추천 추가 요청 (010 home-api 3장) */
public record RecommendationCreateForm(
        @NotNull(message = "프로그램을 골라 주십시오.") Long programId,
        @NotNull(message = "노출 시작을 입력해 주십시오.") Instant startsAt,
        @NotNull(message = "노출 끝을 입력해 주십시오.") Instant endsAt) {
}
