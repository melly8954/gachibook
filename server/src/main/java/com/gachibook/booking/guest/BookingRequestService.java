package com.gachibook.booking.guest;

import com.gachibook.booking.core.Booking;
import com.gachibook.booking.core.BookingDeadlines;
import com.gachibook.booking.core.BookingDetailReader;
import com.gachibook.booking.core.BookingHistoryRepository;
import com.gachibook.booking.core.BookingLock;
import com.gachibook.booking.core.BookingNumberGenerator;
import com.gachibook.booking.core.BookingRepository;
import com.gachibook.common.persistence.ConstraintViolations;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.host.profile.HostRepository;
import com.gachibook.notification.core.BookingNotifications;
import com.gachibook.program.Program;
import com.gachibook.program.ProgramContent;
import com.gachibook.program.ProgramRepository;
import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.program.schedule.ProgramScheduleRepository;
import java.time.Clock;
import java.time.Instant;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/** 예약 신청 (008 FR-001~FR-004, FR-013) */
@Service
public class BookingRequestService {

    private static final String ACTIVE_UNIQUE = "booking_active_unique";

    private final BookingLock lock;
    private final BookingEligibility eligibility;
    private final BookingNumberGenerator numbers;
    private final BookingRepository bookings;
    private final BookingHistoryRepository histories;
    private final ProgramScheduleRepository schedules;
    private final ProgramRepository programs;
    private final HostRepository hosts;
    private final BookingDetailReader details;
    private final BookingNotifications notifications;
    private final TransactionTemplate transaction;
    private final Clock clock;

    public BookingRequestService(BookingLock lock, BookingEligibility eligibility, BookingNumberGenerator numbers,
            BookingRepository bookings, BookingHistoryRepository histories, ProgramScheduleRepository schedules,
            ProgramRepository programs, HostRepository hosts, BookingDetailReader details,
            BookingNotifications notifications, TransactionTemplate transaction, Clock clock) {
        this.lock = lock;
        this.eligibility = eligibility;
        this.numbers = numbers;
        this.bookings = bookings;
        this.histories = histories;
        this.schedules = schedules;
        this.programs = programs;
        this.hosts = hosts;
        this.details = details;
        this.notifications = notifications;
        this.transaction = transaction;
        this.clock = clock;
    }

    /** 신청 화면에 보일 내용. 신청할 수 없으면 신청과 같은 이유로 거절한다 */
    @Transactional(readOnly = true)
    public BookingFormView getForm(long memberId, long scheduleId) {
        ProgramSchedule schedule = schedules.findById(scheduleId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        Program program = programs.findById(schedule.getProgramId()).orElseThrow();
        Instant now = clock.instant();
        eligibility.requireBookable(memberId, program, schedule, now);
        int remainingSeats = eligibility.requireSeats(schedule, 1);
        ProgramContent content = program.getContent();
        Instant cancelDueAt = BookingDeadlines.of(schedule).confirmedGuestCancelDueAt();
        return new BookingFormView(program.getId(), content.getTitle(), details.findCoverUrl(program),
                hosts.findByMemberId(program.getHostMemberId()).orElseThrow().getInfo().getActivityName(),
                scheduleId, schedule.getStartAts(), program.getPlace().getRoadAddress(), content.getDetailAddress(),
                content.getPrice(), remainingSeats, content.getMaxPartySize(),
                Math.min(content.getMaxPartySize(), remainingSeats), content.getConfirmMode(), cancelDueAt,
                now.isBefore(cancelDueAt));
    }

    /** 신청하고 예약의 ID를 돌려줌 */
    public long request(long memberId, BookingRequestForm form) {
        try {
            return transaction.execute(status -> save(memberId, form));
        } catch (DataIntegrityViolationException e) {
            // 일정을 잠그므로 보통은 저장하기 전에 걸린다. 제약을 어긴 트랜잭션에서는 더 조회할 수 없어 끝난 뒤에 찾음
            if (ConstraintViolations.isViolationOf(e, ACTIVE_UNIQUE)) {
                throw bookings.findActiveId(memberId, form.scheduleId())
                        .<RuntimeException>map(BookingEligibility::duplicated).orElse(e);
            }
            throw e;
        }
    }

    private long save(long memberId, BookingRequestForm form) {
        BookingLock.Target target = lock.lockForRequest(memberId, form.scheduleId());
        Program program = target.program();
        ProgramSchedule schedule = target.schedule();
        Instant now = clock.instant();
        eligibility.requireBookable(memberId, program, schedule, now);
        eligibility.requireSamePrice(program, form.unitPrice());
        eligibility.requireWithinPartySize(program, form.people());
        eligibility.requireSeats(schedule, form.people());
        Booking booking = bookings.save(new Booking(numbers.next(now), memberId, schedule.getId(),
                program.getContent().getConfirmMode(), form.people(), program.getContent().getPrice(),
                BookingDeadlines.of(schedule), now));
        histories.save(booking.requested());
        notifications.requested(booking);
        return booking.getId();
    }
}
