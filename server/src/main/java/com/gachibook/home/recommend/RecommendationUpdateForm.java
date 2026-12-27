package com.gachibook.home.recommend;

import jakarta.validation.constraints.NotNull;
import java.time.Instant;

/** 추천의 노출 기간 수정 요청 (010 home-api 3장) */
public record RecommendationUpdateForm(
        @NotNull(message = "노출 시작을 입력해 주십시오.") Instant startsAt,
        @NotNull(message = "노출 끝을 입력해 주십시오.") Instant endsAt,
        @NotNull(message = "화면에서 본 버전이 필요합니다.") Long version) {
}
