package com.gachibook.booking.guest;

import com.gachibook.booking.core.Booking;
import com.gachibook.booking.core.BookingDeadlines;
import com.gachibook.booking.core.BookingReasonView;
import com.gachibook.booking.core.BookingStatus;
import com.gachibook.program.Program;
import com.gachibook.program.ProgramPlace;
import com.gachibook.program.schedule.ProgramSchedule;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** 손님이 보는 예약 상세 (008 C-06, booking-api 1장). 호스트가 탈퇴해 지워진 내용은 null이다 */
public record MyBookingDetail(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String bookingNumber,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) BookingStatus status,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int people,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "신청 당시 1인당 가격") int unitPrice,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long estimatedAmount,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant requestedAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long version,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"object", "null"},
                description = "거절되거나 취소된 사유. 없으면 null") BookingReasonView reason,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}, format = "date-time",
                description = "자동 거절 기한. 신청됨에만 있음") Instant rejectDueAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}, format = "date-time",
                description = "취소와 인원 줄이기 기한. 신청됨과 확정됨에만 있음") Instant guestCancelDueAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) BookedProgram program,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "시간 순서") List<Instant> sessionStartAts,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) String roadAddress,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) String detailAddress,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"object", "null"},
                description = "호스트가 탈퇴해 개인정보가 지워졌으면 null") BookedHost host,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "호스트가 일정에 보낸 안내. 최신순")
        List<Announcement> announcements,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "지금 할 수 있는 동작")
        List<Action> availableActions) {

    @Schema(name = "MyBookingAction")
    public enum Action {
        CANCEL, REDUCE_PEOPLE
    }

    public record BookedProgram(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String title,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) String coverImageUrl,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean deleted,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}, description = "준비물")
            String materials) {
    }

    /** 예약한 프로그램의 호스트. 프로그램 상세의 호스트에 연락처를 더한 것이며, 연락처는 확정된 손님에게만 보인다 (005 FR-005, 008 C-06) */
    public record BookedHost(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "호스트 번호. 프로그램 목록의 호스트 조건에 씀") long id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String activityName,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String intro,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) String profileImageUrl,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "첫 입점이 승인된 KST 달. 예: 2026-12")
            String activeSince,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "공간 사진. 없으면 빈 배열")
            List<String> spaceImageUrls,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                    description = "숫자만. 확정됨이 아니면 null") String phone) {
    }

    @Schema(name = "BookingAnnouncement")
    public record Announcement(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String content,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant sentAt) {
    }

    static MyBookingDetail of(Booking booking, Program program, ProgramSchedule schedule, String coverImageUrl,
            BookingReasonView reason, BookedHost host, List<Announcement> announcements, Instant now) {
        BookingDeadlines deadlines = BookingDeadlines.of(schedule);
        ProgramPlace place = program.getPlace();
        return new MyBookingDetail(booking.getId(), booking.getBookingNumber(), booking.getStatus(),
                booking.getPeople(), booking.getUnitPrice(), booking.getEstimatedAmount(), booking.getRequestedAt(),
                booking.getVersion(), reason,
                booking.getStatus() == BookingStatus.REQUESTED ? booking.getRejectDueAt() : null,
                booking.guestCancelDueAt(deadlines),
                new BookedProgram(program.getId(), program.getContent().getTitle(), coverImageUrl,
                        program.isDeleted(), program.getContent().getMaterials()),
                schedule.getStartAts(), place == null ? null : place.getRoadAddress(),
                program.getContent().getDetailAddress(), host, announcements,
                actionsOf(booking, deadlines, now));
    }

    private static List<Action> actionsOf(Booking booking, BookingDeadlines deadlines, Instant now) {
        List<Action> actions = new ArrayList<>();
        if (booking.isCancellableByGuest(deadlines, now)) {
            actions.add(Action.CANCEL);
        }
        if (booking.isReducible(deadlines, now)) {
            actions.add(Action.REDUCE_PEOPLE);
        }
        return List.copyOf(actions);
    }

    // 호스트의 연락처가 로그에 남지 않게 함 (012 FR-005)
    @Override
    public String toString() {
        return "MyBookingDetail[가림]";
    }
}
