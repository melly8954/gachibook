package com.gachibook.booking.core;

import java.util.Set;

/** 예약 상태 (008 FR-007, data-model 2장) */
public enum BookingStatus {

    REQUESTED, CONFIRMED, REJECTED, CANCELLED_BY_GUEST, CANCELLED_BY_HOST, COMPLETED, NO_SHOW;

    /** 자리를 차지하는 상태 */
    public static final Set<BookingStatus> ACTIVE = Set.of(REQUESTED, CONFIRMED);

    public boolean isActive() {
        return ACTIVE.contains(this);
    }
}
