package com.gachibook.booking.host;

import com.gachibook.booking.core.Booking;
import com.gachibook.booking.core.BookingDeadlines;
import com.gachibook.booking.core.BookingReasonView;
import com.gachibook.booking.core.BookingStatus;
import com.gachibook.program.Program;
import com.gachibook.program.schedule.ProgramSchedule;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** 호스트가 보는 예약 상세 (008 H-08, booking-api 2장). 예약자의 정보는 이름과 연락처뿐이다 (008 FR-012) */
public record HostBookingDetail(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String bookingNumber,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) BookingStatus status,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int people,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "신청한 인원") int initialPeople,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "신청 당시 1인당 가격") int unitPrice,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long estimatedAmount,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant requestedAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "상태나 인원이 마지막으로 바뀐 시각")
        Instant lastChangedAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long version,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"object", "null"},
                description = "거절되거나 취소된 사유. 없으면 null") BookingReasonView reason,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}, format = "date-time",
                description = "자동 거절 기한. 신청됨에만 있음") Instant rejectDueAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) HostedProgram program,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "시간 순서") List<Instant> sessionStartAts,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                description = "탈퇴해 개인정보가 지워졌으면 null") String guestName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                description = "숫자만. 탈퇴해 개인정보가 지워졌으면 null") String guestPhone,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}, format = "date-time",
                description = "호스트 취소 기한. 신청됨과 확정됨에만 있음") Instant hostCancelDueAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}, format = "date-time",
                description = "노쇼 표시 기한. 완료에만 있음") Instant noShowDueAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}, format = "date-time",
                description = "노쇼 철회 기한. 노쇼에만 있음") Instant noShowWithdrawDueAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "지금 할 수 있는 동작")
        List<Action> availableActions) {

    @Schema(name = "HostBookingAction")
    public enum Action {
        CONFIRM, REJECT, CANCEL, MARK_NO_SHOW, WITHDRAW_NO_SHOW
    }

    public record HostedProgram(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String title,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) String coverImageUrl,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean deleted) {
    }

    static HostBookingDetail of(Booking booking, Program program, ProgramSchedule schedule, String coverImageUrl,
            BookingReasonView reason, String guestName, String guestPhone, Instant now) {
        BookingDeadlines deadlines = BookingDeadlines.of(schedule);
        return new HostBookingDetail(booking.getId(), booking.getBookingNumber(), booking.getStatus(),
                booking.getPeople(), booking.getInitialPeople(), booking.getUnitPrice(),
                booking.getEstimatedAmount(), booking.getRequestedAt(), booking.getLastChangedAt(),
                booking.getVersion(), reason,
                booking.getStatus() == BookingStatus.REQUESTED ? booking.getRejectDueAt() : null,
                new HostedProgram(program.getId(), program.getContent().getTitle(), coverImageUrl,
                        program.isDeleted()),
                schedule.getStartAts(), guestName, guestPhone, booking.hostCancelDueAt(deadlines),
                booking.getStatus() == BookingStatus.COMPLETED ? deadlines.noShowDueAt() : null,
                booking.noShowWithdrawDueAt(), actionsOf(booking, deadlines, now));
    }

    /** 지금 할 수 있는 동작. 목록의 행(H-07)도 같은 기준을 쓴다 */
    static List<Action> actionsOf(Booking booking, BookingDeadlines deadlines, Instant now) {
        List<Action> actions = new ArrayList<>();
        if (booking.isConfirmable(now)) {
            actions.add(Action.CONFIRM);
            actions.add(Action.REJECT);
        }
        if (booking.isCancellableByHost(deadlines, now)) {
            actions.add(Action.CANCEL);
        }
        if (booking.isNoShowMarkable(deadlines, now)) {
            actions.add(Action.MARK_NO_SHOW);
        }
        if (booking.isNoShowWithdrawable(now)) {
            actions.add(Action.WITHDRAW_NO_SHOW);
        }
        return List.copyOf(actions);
    }

    // 개인정보가 로그에 남지 않게 함 (012 FR-005)
    @Override
    public String toString() {
        return "HostBookingDetail[가림]";
    }
}
