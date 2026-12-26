package com.gachibook.booking.guest;

import com.gachibook.booking.core.BookingReason;
import com.gachibook.common.response.ApiError;
import com.gachibook.common.response.BusinessException;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** 손님의 예약 취소 (008 FR-006, booking-api 3장). 사유는 고르지 않아도 된다 */
public record BookingCancelForm(
        @Schema(types = {"string", "null"},
                allowableValues = {"SCHEDULE_CHANGE", "PERSONAL", "OTHER_PROGRAM", "OTHER"})
        BookingReason reasonCode,
        @Schema(types = {"string", "null"}, description = "OTHER일 때만 100자까지. 비우면 없는 것으로 본다")
        String reasonText) {

    private static final int TEXT_MAX_LENGTH = 100;

    /** 확인을 마친 사유의 글. 없으면 null */
    String checkedText() {
        if (reasonCode == BookingReason.EXPIRED) {
            throw invalid("reasonCode", "취소 사유를 다시 골라 주세요.");
        }
        String text = reasonText == null ? "" : reasonText.strip();
        if (text.isEmpty()) {
            return null;
        }
        if (reasonCode != BookingReason.OTHER) {
            throw invalid("reasonText", "기타를 골랐을 때만 사유를 적을 수 있어요.");
        }
        if (text.codePointCount(0, text.length()) > TEXT_MAX_LENGTH) {
            throw invalid("reasonText", "사유는 100자까지 적을 수 있어요.");
        }
        return text;
    }

    private static BusinessException invalid(String field, String message) {
        return BusinessException.invalidFields(List.of(new ApiError.FieldError(field, message)));
    }

    // 손님이 쓴 글에 개인정보가 있을 수 있어 로그에 남지 않게 함 (012 FR-005)
    @Override
    public String toString() {
        return "BookingCancelForm[가림]";
    }
}
