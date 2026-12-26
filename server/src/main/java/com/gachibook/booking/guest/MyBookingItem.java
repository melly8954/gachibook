package com.gachibook.booking.guest;

import com.gachibook.booking.core.BookingStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/** 내 예약 목록의 행 (008 C-05, booking-api 1장) */
public record MyBookingItem(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String bookingNumber,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) BookingStatus status,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String programTitle,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                description = "사진이 지워졌으면 null") String coverImageUrl,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean programDeleted,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant firstSessionStartAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int sessionCount,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int people) {
}
