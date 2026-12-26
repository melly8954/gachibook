package com.gachibook.booking.guest;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** 예약 신청 (008 booking-api 1장) */
public record BookingRequestForm(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "일정을 골라 주세요.") Long scheduleId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = PEOPLE_MIN) @Min(value = 1, message = PEOPLE_MIN) Integer people,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "화면에서 본 1인당 가격. 지금 가격과 다르면 거절한다")
        @NotNull(message = "화면에서 본 가격이 필요해요.") Integer unitPrice) {

    static final String PEOPLE_MIN = "인원은 1명 이상이어야 해요.";
}
