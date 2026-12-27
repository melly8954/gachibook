package com.gachibook.booking.admin;

import com.gachibook.booking.core.Booking;
import com.gachibook.booking.core.BookingActor;
import com.gachibook.booking.core.BookingHistory;
import com.gachibook.booking.core.BookingReasonView;
import com.gachibook.booking.core.BookingStatus;
import com.gachibook.member.account.Member;
import com.gachibook.program.Program;
import com.gachibook.program.schedule.ProgramSchedule;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/** 운영자가 보는 예약 상세. 예약자의 이메일과 연락처를 가리지 않는다 (011 FR-004, A-13) */
public record AdminBookingDetail(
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
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}, format = "date-time",
                description = "자동 거절 기한. 신청됨에만 있음") Instant rejectDueAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"object", "null"},
                description = "거절되거나 취소된 사유. 없으면 null") BookingReasonView reason,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) BookedProgram program,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "시간 순서") List<Instant> sessionStartAts,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"object", "null"},
                description = "탈퇴한 회원이면 null") BookingHost host,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"object", "null"},
                description = "탈퇴한 회원이면 null") BookingGuest guest,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "최신순") List<History> histories) {

    // 손님의 예약 상세에 같은 이름의 다른 모양이 있음
    @Schema(name = "AdminBookedProgram")
    public record BookedProgram(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String title,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) String coverImageUrl,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean deleted) {
    }

    public record BookingHost(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long memberId,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String activityName) {
    }

    public record BookingGuest(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long memberId,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String email,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "숫자만") String phone) {

        static BookingGuest of(Member guest) {
            return new BookingGuest(guest.getId(), guest.getName(), guest.getEmail(), guest.getPhone());
        }

        // 개인정보가 로그에 남지 않게 함 (012 FR-005)
        @Override
        public String toString() {
            return "BookingGuest[가림]";
        }
    }

    @Schema(name = "AdminBookingHistory")
    public record History(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant createdAt,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "바뀐 것") BookingHistory.Kind kind,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) BookingActor actor,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "바뀐 뒤의 상태") BookingStatus status,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "바뀐 뒤의 인원") int people,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"object", "null"},
                    description = "없거나 지워졌으면 null") BookingReasonView reason) {

        static History of(BookingHistory history) {
            boolean explained = history.getReasonCode() != null || history.getReasonText() != null;
            return new History(history.getCreatedAt(), history.getKind(), history.getActor(), history.getStatus(),
                    history.getPeople(),
                    explained ? new BookingReasonView(history.getReasonCode(), history.getReasonText()) : null);
        }
    }

    static AdminBookingDetail of(Booking booking, Program program, ProgramSchedule schedule, String coverImageUrl,
            BookingReasonView reason, BookingHost host, Member guest, List<BookingHistory> histories) {
        return new AdminBookingDetail(booking.getId(), booking.getBookingNumber(), booking.getStatus(),
                booking.getPeople(), booking.getInitialPeople(), booking.getUnitPrice(), booking.getEstimatedAmount(),
                booking.getRequestedAt(), booking.getLastChangedAt(),
                booking.getStatus() == BookingStatus.REQUESTED ? booking.getRejectDueAt() : null, reason,
                new BookedProgram(program.getId(), program.getContent().getTitle(), coverImageUrl,
                        program.isDeleted()),
                schedule.getStartAts(), host, guest == null ? null : BookingGuest.of(guest),
                histories.stream().map(History::of).toList());
    }

    // 개인정보가 로그에 남지 않게 함 (012 FR-005)
    @Override
    public String toString() {
        return "AdminBookingDetail[가림]";
    }
}
