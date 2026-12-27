package com.gachibook.program.schedule;

import com.gachibook.booking.core.ScheduleBookings;
import com.gachibook.program.ProgramContent;
import com.gachibook.notification.announcement.ScheduleAnnouncement;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** 호스트가 보는 일정. 목록의 행도 같다 (006 program-api 2장) */
public record ScheduleDetail(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ScheduleStatus status,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED,
                description = "첫 회차가 시작되었는지. 참이거나 취소됐으면 수정, 정원 변경, 취소를 할 수 없다")
        boolean started,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "예정 일정의 예약 마감이 지났는지")
        boolean bookingClosed,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "시간 순서") List<Session> sessions,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int capacity,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED,
                description = "신청됨이나 확정됨 예약이 있는지. 참이면 회차 일시를 바꿀 수 없다")
        boolean hasActiveBooking,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "예약을 받은 적이 없어 삭제할 수 있는지")
        boolean deletable,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "활성 예약이 차지한 인원. 정원의 하한이다")
        long takenSeats,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long remainingSeats,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "처리를 기다리는 신청 수")
        long pendingBookingCount,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "손님에게 보낸 안내의 수")
        long announcementCount,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED,
                description = "안내를 보낼 수 있는 일정인지. 하루 횟수는 넣지 않는다")
        boolean announceable,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) String cancelReason,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}, format = "date-time")
        Instant cancelledAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long version) {

    @Schema(name = "ScheduleSession")
    public record Session(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant startAt,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant endAt) {
    }

    /**
     * @param program 일정이 있으므로 소요 시간이 있는 내용
     * @param announcementCount 보낸 안내의 수
     */
    static ScheduleDetail of(ProgramSchedule schedule, ProgramContent program, ScheduleBookings bookings,
            long announcementCount, Instant now) {
        ScheduleStatus status = schedule.statusAt(now);
        Duration duration = Duration.ofMinutes(program.getDurationMinutes());
        Instant closeAt = SessionRules.closeAt(schedule.getFirstStartAt(), program);
        return new ScheduleDetail(schedule.getId(), status, schedule.isStartedAt(now),
                status == ScheduleStatus.UPCOMING && !closeAt.isAfter(now),
                schedule.getStartAts().stream().map(startAt -> new Session(startAt, startAt.plus(duration))).toList(),
                schedule.getCapacity(), bookings.hasActive(), bookings.totalCount() == 0, bookings.takenSeats(),
                schedule.getCapacity() - bookings.takenSeats(), bookings.pendingCount(), announcementCount,
                bookings.hasActive() && ScheduleAnnouncement.isOpen(schedule, duration, now), schedule.getCancelReason(),
                schedule.getCancelledAt(), schedule.getVersion());
    }
}
