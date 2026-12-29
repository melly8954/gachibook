package com.gachibook.booking.host;

import com.gachibook.booking.core.Booking;
import com.gachibook.booking.core.BookingDeadlines;
import com.gachibook.booking.core.BookingStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** 호스트의 예약 목록의 행 (008 H-07, booking-api 2장) */
public record HostBookingItem(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String bookingNumber,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String programTitle,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant firstSessionStartAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int sessionCount,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                description = "탈퇴해 개인정보가 지워졌으면 null") String guestName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                description = "숫자만. 탈퇴해 개인정보가 지워졌으면 null") String guestPhone,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int people,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) BookingStatus status,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant requestedAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}, format = "date-time",
                description = "자동 거절 기한. 신청됨에만 있음") Instant rejectDueAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "자동 거절까지 24시간 이내인 신청됨")
        boolean rejectDueSoon,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "지금 확정할 수 있는지") boolean confirmable,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "지금 할 수 있는 동작")
        List<HostBookingDetail.Action> availableActions) {

    private static final Duration SOON = Duration.ofHours(24);

    static HostBookingItem of(Booking booking, String programTitle, BookingDeadlines deadlines, int sessionCount,
            String guestName, String guestPhone, Instant now) {
        boolean confirmable = booking.isConfirmable(now);
        return new HostBookingItem(booking.getId(), booking.getBookingNumber(), programTitle,
                deadlines.firstStartAt(), sessionCount, guestName, guestPhone, booking.getPeople(), booking.getStatus(),
                booking.getRequestedAt(),
                booking.getStatus() == BookingStatus.REQUESTED ? booking.getRejectDueAt() : null,
                confirmable && !booking.getRejectDueAt().isAfter(now.plus(SOON)), confirmable,
                HostBookingDetail.actionsOf(booking, deadlines, now));
    }

    // 개인정보가 로그에 남지 않게 함 (012 FR-005)
    @Override
    public String toString() {
        return "HostBookingItem[가림]";
    }
}
