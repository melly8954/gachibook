package com.gachibook.program.schedule;

import com.gachibook.booking.core.BookingPresence;
import com.gachibook.booking.core.ScheduleBookings;
import com.gachibook.booking.core.ScheduleCancellation;
import com.gachibook.common.persistence.AlreadyProcessedException;
import com.gachibook.common.persistence.VersionCheck;
import com.gachibook.common.response.ApiError.FieldError;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.notification.announcement.ScheduleAnnouncementRepository;
import com.gachibook.program.Program;
import com.gachibook.program.ProgramContent;
import com.gachibook.program.ProgramLock;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 일정의 등록, 수정, 취소, 삭제 (006 FR-004, FR-006, FR-007)
 *
 * <p>프로그램 행을 먼저 잠가 유형, 소요 시간, 삭제, 예약 신청과 엇갈리지 않게 한다. 기다리는 사이에 첫 회차가 시작될 수 있어 지금 시각은
 * 잠근 뒤에 구한다(006 research R5, R11).
 */
@Service
@Transactional
public class ScheduleService {

    private final ProgramScheduleRepository schedules;
    private final ProgramLock lock;
    private final BookingPresence bookings;
    private final ScheduleCancellation cancellation;
    private final ScheduleAnnouncementRepository announcements;
    private final Clock clock;

    public ScheduleService(ProgramScheduleRepository schedules, ProgramLock lock, BookingPresence bookings,
            ScheduleCancellation cancellation, ScheduleAnnouncementRepository announcements, Clock clock) {
        this.schedules = schedules;
        this.lock = lock;
        this.bookings = bookings;
        this.cancellation = cancellation;
        this.announcements = announcements;
        this.clock = clock;
    }

    /** 등록. 활동 중인 호스트만 할 수 있다 */
    public ScheduleDetail create(long memberId, long programId, ScheduleForm form) {
        lock.requireOwned(memberId, programId);
        lock.lockActiveHost(memberId);
        ProgramContent program = lock.lockOwned(memberId, programId).getContent();
        // 006 FR-004: 회차 수와 겹침을 판단하려면 유형과 소요 시간이 있어야 함
        if (program.getType() == null || program.getDurationMinutes() == null) {
            throw new BusinessException(ErrorCode.SCHEDULE_PROGRAM_INCOMPLETE);
        }
        Instant now = clock.instant();
        rejectIfAny(SessionRules.check(program, form.startAts(), now));
        ProgramSchedule schedule = schedules.saveAndFlush(
                new ProgramSchedule(programId, form.capacity(), form.startAts()));
        return ScheduleDetail.of(schedule, program, bookings.countOf(schedule.getId()), 0, now);
    }

    /** 회차와 정원의 수정. 회차가 그대로면 일시의 규칙을 다시 확인하지 않는다 */
    public ScheduleDetail update(long memberId, long programId, long id, ScheduleForm form) {
        if (form.version() == null) {
            throw BusinessException.invalidFields(
                    List.of(new FieldError("version", "화면에서 본 버전이 필요해요.")));
        }
        Program program = lock.lockOwned(memberId, programId);
        Instant now = clock.instant();
        ProgramSchedule schedule = findChangeable(programId, id, form.version(), now);
        ScheduleBookings booked = bookings.countOf(id);
        List<FieldError> errors = new ArrayList<>();
        if (!form.startAts().equals(schedule.getStartAts())) {
            errors.addAll(checkMove(program.getContent(), form.startAts(), booked, now));
        }
        checkCapacity(errors, form.capacity(), booked);
        rejectIfAny(errors);
        schedule.change(form.capacity(), form.startAts());
        return saved(schedule, program, now);
    }

    /** 정원 변경 */
    public ScheduleDetail changeCapacity(long memberId, long programId, long id, int capacity, long version) {
        Program program = lock.lockOwned(memberId, programId);
        Instant now = clock.instant();
        ProgramSchedule schedule = findChangeable(programId, id, version, now);
        List<FieldError> errors = new ArrayList<>();
        checkCapacity(errors, capacity, bookings.countOf(id));
        rejectIfAny(errors);
        schedule.changeCapacity(capacity);
        return saved(schedule, program, now);
    }

    /** 사유를 적은 취소. 활성 예약도 같은 사유로 취소한다 */
    public ScheduleDetail cancel(long memberId, long programId, long id, String reason, long version) {
        Program program = lock.lockOwned(memberId, programId);
        Instant now = clock.instant();
        ProgramSchedule schedule = findChangeable(programId, id, version, now);
        schedule.cancel(reason.strip(), now);
        cancellation.cancelAll(id, reason.strip());
        return saved(schedule, program, now);
    }

    /** 삭제. 취소되었거나 시작된 일정도 지울 수 있지만, 예약을 받은 적이 있으면 끝난 예약뿐이어도 지울 수 없다 */
    public void delete(long memberId, long programId, long id, long version) {
        lock.lockOwned(memberId, programId);
        ProgramSchedule schedule = find(programId, id);
        // 006 FR-007: 지난 예약이 가리키는 일정은 남김
        if (bookings.countOf(id).totalCount() > 0) {
            throw new BusinessException(ErrorCode.SCHEDULE_HAS_BOOKING);
        }
        VersionCheck.requireSame(schedule, version);
        schedules.delete(schedule);
    }

    // 006 FR-006, FR-007: 취소했거나 첫 회차가 시작된 일정은 고치거나 취소할 수 없음
    private ProgramSchedule findChangeable(long programId, long id, long version, Instant now) {
        ProgramSchedule schedule = find(programId, id);
        if (schedule.statusAt(now) == ScheduleStatus.CANCELLED) {
            throw new AlreadyProcessedException(ScheduleStatus.CANCELLED);
        }
        if (schedule.isStartedAt(now)) {
            throw new BusinessException(ErrorCode.SCHEDULE_ALREADY_STARTED);
        }
        VersionCheck.requireSame(schedule, version);
        return schedule;
    }

    private ProgramSchedule find(long programId, long id) {
        return schedules.findByIdAndProgramId(id, programId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }

    private static List<FieldError> checkMove(ProgramContent program, List<Instant> startAts,
            ScheduleBookings booked, Instant now) {
        // 006 FR-007: 손님이 예약한 일시는 바꾸지 않음
        if (booked.hasActive()) {
            return List.of(new FieldError("sessions", "예약이 있어 회차 일시를 바꿀 수 없어요."));
        }
        return SessionRules.check(program, startAts, now);
    }

    // 006 FR-006: 정원은 자리를 차지한 인원보다 작을 수 없음
    private static void checkCapacity(List<FieldError> errors, int capacity, ScheduleBookings booked) {
        if (capacity < booked.takenSeats()) {
            errors.add(new FieldError("capacity",
                    "이미 %d명이 예약해 그보다 적게 줄일 수 없어요.".formatted(booked.takenSeats())));
        }
    }

    private static void rejectIfAny(List<FieldError> errors) {
        if (!errors.isEmpty()) {
            throw BusinessException.invalidFields(errors);
        }
    }

    private ScheduleDetail saved(ProgramSchedule schedule, Program program, Instant now) {
        schedules.flush();
        return ScheduleDetail.of(schedule, program.getContent(), bookings.countOf(schedule.getId()),
                announcements.countByScheduleId(schedule.getId()), now);
    }
}
