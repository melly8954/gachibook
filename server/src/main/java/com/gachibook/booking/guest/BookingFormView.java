package com.gachibook.booking.guest;

import com.gachibook.program.ConfirmMode;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/** 예약 신청 화면의 내용 (008 C-04, booking-api 1장) */
public record BookingFormView(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long programId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String programTitle,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String coverImageUrl,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String hostActivityName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long scheduleId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "시간 순서") List<Instant> sessionStartAts,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String roadAddress,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) String detailAddress,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int unitPrice,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int remainingSeats,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int maxPartySize,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "1회 최대 인원과 잔여석 중 작은 값")
        int selectableMaxPeople,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ConfirmMode confirmMode,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "확정된 뒤 손님이 취소할 수 있는 기한")
        Instant guestCancelDueAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "거짓이면 확정된 뒤에는 취소할 수 없다")
        boolean cancellableAfterConfirm) {
}
