package com.gachibook.program.search;

import com.gachibook.common.time.ClockConfig;
import java.time.Instant;
import java.time.LocalDate;

/**
 * 첫 회차가 들어야 하는 기간 (007 C-02)
 *
 * @param from 포함. 제한이 없으면 null
 * @param until 미포함. 제한이 없으면 null
 */
record SchedulePeriod(Instant from, Instant until) {

    static final SchedulePeriod ALL = new SchedulePeriod(null, null);

    /** 양 끝 날을 포함하는 기간. 날짜는 KST다 */
    static SchedulePeriod ofDates(LocalDate from, LocalDate to) {
        return new SchedulePeriod(from == null ? null : startOf(from), to == null ? null : startOf(to.plusDays(1)));
    }

    private static Instant startOf(LocalDate date) {
        return date.atStartOfDay(ClockConfig.KST).toInstant();
    }
}
