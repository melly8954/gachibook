package com.gachibook.booking.guest;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** 인원 줄이기 (008 FR-015, booking-api 1장) */
public record BookingPeopleForm(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "지금 인원보다 적어야 한다")
        @NotNull(message = BookingRequestForm.PEOPLE_MIN) @Min(value = 1, message = BookingRequestForm.PEOPLE_MIN)
        Integer people,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "화면에서 본 버전이 필요해요.") Long version) {
}
