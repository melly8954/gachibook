package com.gachibook.booking.core;

import io.swagger.v3.oas.annotations.media.Schema;

/** 거절되거나 취소된 사유. 정해진 값과 글 가운데 하나는 있다 */
public record BookingReasonView(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) BookingReason code,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) String text) {

    // 손님이 쓴 글에 개인정보가 있을 수 있어 로그에 남지 않게 함 (012 FR-005)
    @Override
    public String toString() {
        return "BookingReasonView[가림]";
    }
}
