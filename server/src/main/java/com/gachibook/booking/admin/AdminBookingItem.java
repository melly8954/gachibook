package com.gachibook.booking.admin;

import com.gachibook.booking.core.Booking;
import com.gachibook.booking.core.BookingStatus;
import com.gachibook.common.privacy.PhoneMask;
import com.gachibook.program.Program;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/** 운영자의 예약 목록의 행. 연락처는 가린 값만 있다 (011 FR-004, A-12) */
public record AdminBookingItem(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String bookingNumber,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String programTitle,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean programDeleted,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                description = "탈퇴한 회원이면 null") String hostActivityName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant firstSessionStartAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int sessionCount,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                description = "탈퇴한 회원이면 null") String guestName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                description = "탈퇴한 회원이면 null") String maskedGuestPhone,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int people,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) BookingStatus status,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant requestedAt) {

    static AdminBookingItem of(Booking booking, Program program, String hostActivityName, Instant firstSessionStartAt,
            int sessionCount, String guestName, String guestPhone) {
        return new AdminBookingItem(booking.getId(), booking.getBookingNumber(), program.getContent().getTitle(),
                program.isDeleted(), hostActivityName, firstSessionStartAt, sessionCount, guestName,
                guestPhone == null ? null : PhoneMask.mask(guestPhone), booking.getPeople(), booking.getStatus(),
                booking.getRequestedAt());
    }

    // 개인정보가 로그에 남지 않게 함 (012 FR-005)
    @Override
    public String toString() {
        return "AdminBookingItem[가림]";
    }
}
