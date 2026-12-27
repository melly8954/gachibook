package com.gachibook.booking.core;

import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.member.account.Member;
import com.gachibook.member.account.MemberRepository;
import com.gachibook.program.Program;
import com.gachibook.program.ProgramRepository;
import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.program.schedule.ProgramScheduleRepository;
import java.util.List;
import java.util.stream.LongStream;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 예약을 만들고 바꾸는 처리의 잠금 (008 research R2)
 *
 * <p>잠그는 순서는 {@code member → program → program_schedule → booking → booking_history}다. 잠글 대상은 번호만 먼저 읽는다.
 * 엔티티를 먼저 읽으면 잠근 뒤에도 옛 값이 보인다. 지금 시각도 잠근 뒤에 구한다.
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class BookingLock {

    /** 신청하거나 안내할 일정과 그 프로그램 */
    public record Target(Program program, ProgramSchedule schedule) {
    }

    private final MemberRepository members;
    private final ProgramRepository programs;
    private final ProgramScheduleRepository schedules;
    private final BookingRepository bookings;

    public BookingLock(MemberRepository members, ProgramRepository programs, ProgramScheduleRepository schedules,
            BookingRepository bookings) {
        this.members = members;
        this.programs = programs;
        this.schedules = schedules;
        this.bookings = bookings;
    }

    /** 신청의 잠금. 같은 일정의 신청은 차례로 처리되고, 탈퇴, 정지, 비공개, 일정 취소와 엇갈리지 않는다 */
    public Target lockForRequest(long guestId, long scheduleId) {
        long programId = schedules.findProgramId(scheduleId).orElseThrow(BookingLock::notFound);
        long hostMemberId = programs.findHostMemberId(programId).orElseThrow(BookingLock::notFound);
        LongStream.of(guestId, hostMemberId).distinct().sorted().forEach(members::findForShare);
        // 기다리는 동안 탈퇴했으면 로그인하지 않은 것으로 봄
        members.findById(guestId).filter(Member::isActive)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHENTICATED));
        Program program = programs.findForShare(programId).orElseThrow(BookingLock::notFound);
        return new Target(program, schedules.findForUpdate(scheduleId).orElseThrow(BookingLock::notFound));
    }

    /** 안내를 보낼 자기 일정의 잠금. 같은 일정의 안내는 차례로 처리되고, 정지, 탈퇴, 일정 취소와 엇갈리지 않는다 (009 research R12) */
    public Target lockForAnnouncement(long hostMemberId, long programId, long scheduleId) {
        if (!programs.existsByIdAndHostMemberIdAndDeletedAtIsNull(programId, hostMemberId)) {
            throw notFound();
        }
        members.findForShare(hostMemberId).filter(Member::isActive)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHENTICATED));
        Program program = programs.findForShare(programId).filter(found -> !found.isDeleted())
                .orElseThrow(BookingLock::notFound);
        ProgramSchedule schedule = schedules.findForUpdate(scheduleId)
                .filter(found -> found.getProgramId() == programId).orElseThrow(BookingLock::notFound);
        return new Target(program, schedule);
    }

    /** 일정의 활성 예약을 번호 순서로 공유 잠금. 기다리는 사이 끝난 예약은 뺀다 */
    public List<Booking> lockActive(long scheduleId) {
        return bookings.findActiveIdsByScheduleId(scheduleId).stream()
                .map(id -> bookings.findForShare(id).orElseThrow())
                .filter(booking -> booking.getStatus().isActive()).toList();
    }

    /** 손님 자신의 예약. 남의 예약은 없는 것과 같다 (001 FR-016) */
    public Booking lockOwned(long memberId, long id) {
        if (!bookings.existsByIdAndMemberId(id, memberId)) {
            throw notFound();
        }
        return bookings.findForUpdate(id).orElseThrow(BookingLock::notFound);
    }

    /** 자기 프로그램에 들어온 예약 */
    public Booking lockHosted(long hostMemberId, long id) {
        bookings.findHostedProgramId(id, hostMemberId).orElseThrow(BookingLock::notFound);
        return bookings.findForUpdate(id).orElseThrow(BookingLock::notFound);
    }

    private static BusinessException notFound() {
        return new BusinessException(ErrorCode.NOT_FOUND);
    }
}
