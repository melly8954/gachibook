package com.gachibook.member.account;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/** 탈퇴한 회원의 개인정보를 지울 시각. 화면이 7일을 더하지 않게 서버가 계산해 준다 (004 research R8) */
public record WithdrawalSchedule(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "삭제 예정 시각") Instant deletionScheduledAt) {
}
