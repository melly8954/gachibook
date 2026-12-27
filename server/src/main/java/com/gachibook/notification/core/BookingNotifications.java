package com.gachibook.notification.core;

import com.gachibook.booking.core.Booking;
import com.gachibook.booking.core.BookingReason;
import com.gachibook.booking.core.BookingStatus;
import com.gachibook.notification.core.NotificationMessage.BookingInfo;
import com.gachibook.program.Program;
import com.gachibook.program.ProgramContent;
import com.gachibook.program.ProgramPlace;
import com.gachibook.program.ProgramRepository;
import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.program.schedule.ProgramScheduleRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 예약에 일이 생겼을 때의 알림 (009 FR-001)
 *
 * <p>예약의 상태나 인원을 바꾼 뒤 같은 트랜잭션에서 부른다. 받는 회원과 문구에 쓸 내용은 여기서 읽는다.
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class BookingNotifications {

    // 문구에 쓰는 예약의 내용과 받을 호스트
    private record Subject(BookingInfo info, Program program, ProgramSchedule schedule) {
    }

    private final NotificationRecorder recorder;
    private final ProgramScheduleRepository schedules;
    private final ProgramRepository programs;
    private final Clock clock;

    public BookingNotifications(NotificationRecorder recorder, ProgramScheduleRepository schedules,
            ProgramRepository programs, Clock clock) {
        this.recorder = recorder;
        this.schedules = schedules;
        this.programs = programs;
        this.clock = clock;
    }

    /** 새 신청. 자동으로 확정된 손님은 신청 화면에서 결과를 보므로 호스트에게만 알린다 */
    public void requested(Booking booking) {
        BookingInfo info = subjectOf(booking).info();
        toHost(booking, booking.getStatus() == BookingStatus.CONFIRMED
                ? NotificationMessage.bookingAutoConfirmed(info, booking.getPeople())
                : NotificationMessage.bookingRequested(info, booking.getPeople(), booking.getRejectDueAt()));
    }

    public void confirmed(Booking booking) {
        toGuest(booking, NotificationMessage.bookingConfirmed(subjectOf(booking).info(), clock.instant()));
    }

    public void rejected(Booking booking, String reason) {
        toGuest(booking, NotificationMessage.bookingRejected(subjectOf(booking).info(), reason));
    }

    public void expired(Booking booking) {
        toGuest(booking, NotificationMessage.bookingExpired(subjectOf(booking).info()));
    }

    public void cancelledByHost(Booking booking, String reason) {
        toGuest(booking, NotificationMessage.bookingCancelledByHost(subjectOf(booking).info(), reason));
    }

    public void cancelledWithSchedule(Booking booking, String reason) {
        toGuest(booking,
                NotificationMessage.scheduleCancelled(subjectOf(booking).info(), reason, clock.instant()));
    }

    /** @param reasonCode 고르지 않았으면 null */
    public void cancelledByGuest(Booking booking, BookingReason reasonCode, String reasonText) {
        String reason = reasonText == null ? labelOf(reasonCode) : reasonText;
        toHost(booking, NotificationMessage.bookingCancelledByGuest(subjectOf(booking).info(), reason));
    }

    public void peopleReduced(Booking booking, int before) {
        toHost(booking,
                NotificationMessage.bookingPeopleReduced(subjectOf(booking).info(), before, booking.getPeople()));
    }

    /** 호스트가 일정의 손님에게 보낸 안내 (009 FR-007) */
    public void announced(Booking booking, long announcementId, String content) {
        toGuest(booking,
                NotificationMessage.scheduleAnnouncement(subjectOf(booking).info(), announcementId, content));
    }

    public void noShowMarked(Booking booking) {
        toGuest(booking, NotificationMessage.noShowMarked(subjectOf(booking).info()));
    }

    public void noShowWithdrawn(Booking booking) {
        toGuest(booking, NotificationMessage.noShowWithdrawn(subjectOf(booking).info()));
    }

    /** 회차 전날 안내. 그 회차로 이미 만들었으면 다시 만들지 않는다 */
    public void sessionTomorrow(Booking booking, int sessionNo) {
        Subject subject = subjectOf(booking);
        Instant startAt = subject.schedule().getStartAts().get(sessionNo - 1);
        toGuest(booking, NotificationMessage.sessionReminder(subject.info(), sessionNo, startAt,
                addressOf(subject.program()), clock.instant()));
    }

    /** 처리 기한 임박. 그 예약으로 이미 만들었으면 다시 만들지 않는다 */
    public void dueSoon(Booking booking) {
        toHost(booking, NotificationMessage.bookingDueSoon(subjectOf(booking).info(), booking.getRejectDueAt()));
    }

    private void toGuest(Booking booking, NotificationMessage message) {
        recorder.record(booking.getMemberId(), message);
    }

    private void toHost(Booking booking, NotificationMessage message) {
        recorder.record(subjectOf(booking).program().getHostMemberId(), message);
    }

    // 한 트랜잭션에서는 영속성 컨텍스트가 돌려주므로 다시 불러도 조회하지 않음
    private Subject subjectOf(Booking booking) {
        ProgramSchedule schedule = schedules.findById(booking.getScheduleId()).orElseThrow();
        Program program = programs.findById(schedule.getProgramId()).orElseThrow();
        return new Subject(new BookingInfo(booking.getId(), booking.getBookingNumber(),
                program.getContent().getTitle(), schedule.getFirstStartAt(), schedule.getStartAts().size()), program,
                schedule);
    }

    private static String addressOf(Program program) {
        ProgramPlace place = program.getPlace();
        ProgramContent content = program.getContent();
        String address = Stream.of(place == null ? null : place.getRoadAddress(), content.getDetailAddress())
                .filter(Objects::nonNull).collect(Collectors.joining(" "));
        return address.isEmpty() ? null : address;
    }

    // 화면의 이름(packages/shared의 labels.ts)과 같음
    private static String labelOf(BookingReason code) {
        return switch (code) {
            case null -> null;
            case SCHEDULE_CHANGE -> "일정 변경";
            case PERSONAL -> "개인 사정";
            case OTHER_PROGRAM -> "다른 프로그램 예약";
            case OTHER -> "기타";
            case EXPIRED -> throw new IllegalArgumentException("손님이 고를 수 없는 사유");
        };
    }
}
