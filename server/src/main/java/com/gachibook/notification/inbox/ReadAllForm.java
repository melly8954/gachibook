package com.gachibook.notification.inbox;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/** 모두 읽음 (009 research R13) */
public record ReadAllForm(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "화면이 받은 가장 최근 알림. 그 뒤에 온 알림은 바꾸지 않는다")
        @NotNull(message = "화면에서 본 마지막 알림이 필요해요.") Long lastId) {
}
