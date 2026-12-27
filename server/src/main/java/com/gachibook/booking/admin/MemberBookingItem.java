package com.gachibook.booking.admin;

import com.gachibook.booking.core.Booking;
import com.gachibook.booking.core.BookingStatus;
import com.gachibook.program.Program;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/** 회원 상세에 보이는 예약 이력의 행. 개인정보는 없다 (011 A-09, operations-api 1장) */
public record MemberBookingItem(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String bookingNumber,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String programTitle,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean programDeleted,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant firstSessionStartAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int sessionCount,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int people,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) BookingStatus status,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant requestedAt) {

    static MemberBookingItem of(Booking booking, Program program, Instant firstSessionStartAt, int sessionCount) {
        return new MemberBookingItem(booking.getId(), booking.getBookingNumber(), program.getContent().getTitle(),
                program.isDeleted(), firstSessionStartAt, sessionCount, booking.getPeople(), booking.getStatus(),
                booking.getRequestedAt());
    }
}
