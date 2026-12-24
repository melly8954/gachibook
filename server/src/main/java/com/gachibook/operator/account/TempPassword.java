package com.gachibook.operator.account;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/** 임시 비밀번호 응답. 이 응답에서만 볼 수 있다 (002 operator-api 3장) */
public record TempPassword(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String tempPassword,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant tempPasswordExpiresAt) {

    // 응답 본문이 로그에 남아도 비밀번호가 드러나지 않게 함 (012 FR-005)
    @Override
    public String toString() {
        return "TempPassword[가림]";
    }
}
