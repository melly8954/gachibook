package com.gachibook.booking.core;

import com.gachibook.program.schedule.ProgramSchedule;
import java.time.Duration;
import java.time.Instant;

/**
 * 예약 처리의 기한 계산 (008 research R6). 지금 시각이 기한보다 앞일 때만 할 수 있다
 *
 * @param firstStartAt 첫 회차 시작
 * @param lastStartAt 마지막 회차 시작
 */
public record BookingDeadlines(Instant firstStartAt, Instant lastStartAt) {

    // 008 FR-005
    private static final Duration APPROVAL_LIMIT = Duration.ofHours(48);
    // 008 FR-006
    private static final Duration GUEST_CANCEL_BEFORE = Duration.ofHours(24);
    // 008 FR-014
    private static final Duration NO_SHOW_LIMIT = Duration.ofHours(72);
    private static final Duration NO_SHOW_WITHDRAW_LIMIT = Duration.ofDays(7);

    public static BookingDeadlines of(ProgramSchedule schedule) {
        return new BookingDeadlines(schedule.getFirstStartAt(), schedule.getLastStartAt());
    }

    /** 기한 시각이 되면 지난 것으로 본다 */
    static boolean isBefore(Instant now, Instant dueAt) {
        return now.isBefore(dueAt);
    }

    /** 신청됨의 확정, 거절, 취소, 인원 줄이기 기한이기도 하다 */
    public Instant rejectDueAt(Instant requestedAt) {
        Instant limit = requestedAt.plus(APPROVAL_LIMIT);
        return limit.isBefore(firstStartAt) ? limit : firstStartAt;
    }

    /** 확정된 예약의 손님 취소와 인원 줄이기 */
    public Instant confirmedGuestCancelDueAt() {
        return firstStartAt.minus(GUEST_CANCEL_BEFORE);
    }

    /** 확정된 예약의 호스트 취소 */
    public Instant confirmedHostCancelDueAt() {
        return firstStartAt;
    }

    public Instant completeAt() {
        return lastStartAt;
    }

    public Instant noShowDueAt() {
        return lastStartAt.plus(NO_SHOW_LIMIT);
    }

    public static Instant noShowWithdrawDueAt(Instant markedAt) {
        return markedAt.plus(NO_SHOW_WITHDRAW_LIMIT);
    }
}
