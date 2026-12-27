package com.gachibook.booking.core;

/**
 * 일정 하나에 들어온 예약의 수
 *
 * @param takenSeats 활성 예약이 차지한 인원
 * @param pendingCount 신청됨 건수
 * @param activeCount 신청됨과 확정됨 건수
 * @param totalCount 끝난 것까지 모든 예약의 건수
 */
public record ScheduleBookings(long scheduleId, long takenSeats, long pendingCount, long activeCount,
        long totalCount) {

    static ScheduleBookings none(long scheduleId) {
        return new ScheduleBookings(scheduleId, 0, 0, 0, 0);
    }

    public boolean hasActive() {
        return activeCount > 0;
    }
}
