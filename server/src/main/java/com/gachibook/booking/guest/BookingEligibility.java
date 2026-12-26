package com.gachibook.booking.guest;

import static com.gachibook.program.QProgram.program;

import com.gachibook.booking.core.BookingRepository;
import com.gachibook.booking.core.BookingSeats;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.host.profile.HostRepository;
import com.gachibook.host.profile.HostStatus;
import com.gachibook.member.account.Member;
import com.gachibook.member.account.MemberRepository;
import com.gachibook.program.GuestVisibility;
import com.gachibook.program.Program;
import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.program.search.ScheduleView;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 예약을 신청할 수 있는지의 확인 (008 FR-001, FR-003, FR-013, research R3)
 *
 * <p>신청은 잠근 뒤에, 신청 화면은 잠그지 않고 같은 확인을 한다. 처음 걸린 이유로 거절하며, 바뀔 수 없는 이유를 먼저 알린다.
 */
@Component
@Transactional(propagation = Propagation.MANDATORY, readOnly = true)
class BookingEligibility {

    /** 지금 신청을 받지 않는 이유 */
    enum Unavailable {
        DEADLINE_PASSED, SCHEDULE_CANCELLED, PROGRAM_UNAVAILABLE
    }

    private final JPAQueryFactory queries;
    private final BookingRepository bookings;
    private final BookingSeats seats;
    private final HostRepository hosts;
    private final MemberRepository members;

    BookingEligibility(EntityManager entityManager, BookingRepository bookings, BookingSeats seats,
            HostRepository hosts, MemberRepository members) {
        this.queries = new JPAQueryFactory(entityManager);
        this.bookings = bookings;
        this.seats = seats;
        this.hosts = hosts;
        this.members = members;
    }

    /** 가격과 인원을 뺀 조건의 확인 */
    void requireBookable(long memberId, Program target, ProgramSchedule schedule, Instant now) {
        // 작성 중인 프로그램이 있다는 것을 알리지 않음
        if (!target.wasPublished()) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        if (target.getHostMemberId() == memberId) {
            throw new BusinessException(ErrorCode.BOOKING_OWN_PROGRAM);
        }
        bookings.findActiveId(memberId, schedule.getId()).ifPresent(id -> {
            throw duplicated(id);
        });
        if (!isVisible(target) || !isHostActive(target.getHostMemberId())) {
            throw unavailable(Unavailable.PROGRAM_UNAVAILABLE);
        }
        if (schedule.getCancelledAt() != null) {
            throw unavailable(Unavailable.SCHEDULE_CANCELLED);
        }
        // 006 FR-012: 마감 시각이 되면 받지 않음
        if (!ScheduleView.closeAt(schedule.getFirstStartAt(), target.getContent().getBookingCloseHours())
                .isAfter(now)) {
            throw unavailable(Unavailable.DEADLINE_PASSED);
        }
    }

    /** 손님이 화면에서 본 가격이 지금 가격인지 확인 */
    void requireSamePrice(Program target, int seenUnitPrice) {
        int unitPrice = target.getContent().getPrice();
        if (unitPrice != seenUnitPrice) {
            throw new BusinessException(ErrorCode.BOOKING_PRICE_CHANGED, null, Map.of("unitPrice", unitPrice));
        }
    }

    void requireWithinPartySize(Program target, int people) {
        int maxPartySize = target.getContent().getMaxPartySize();
        if (people > maxPartySize) {
            throw new BusinessException(ErrorCode.BOOKING_PEOPLE_LIMIT_EXCEEDED, null,
                    Map.of("maxPartySize", maxPartySize));
        }
    }

    /** 자리가 그만큼 남았는지 확인하고 잔여석을 돌려줌 (008 FR-002) */
    int requireSeats(ProgramSchedule schedule, int people) {
        int remainingSeats = seats.getRemaining(schedule);
        if (people > remainingSeats) {
            throw new BusinessException(ErrorCode.BOOKING_CAPACITY_EXCEEDED, null,
                    Map.of("remainingSeats", remainingSeats));
        }
        return remainingSeats;
    }

    static BusinessException duplicated(long bookingId) {
        return new BusinessException(ErrorCode.BOOKING_DUPLICATED, null, Map.of("bookingId", bookingId));
    }

    private static BusinessException unavailable(Unavailable reason) {
        return new BusinessException(ErrorCode.BOOKING_UNAVAILABLE, null, Map.of("reason", reason.name()));
    }

    private boolean isVisible(Program target) {
        return queries.selectOne().from(program)
                .where(program.id.eq(target.getId()), GuestVisibility.exceptSchedule()).fetchFirst() != null;
    }

    private boolean isHostActive(long hostMemberId) {
        return members.findById(hostMemberId).filter(Member::isActive).isPresent()
                && hosts.findByMemberId(hostMemberId).filter(host -> host.getStatus() == HostStatus.ACTIVE).isPresent();
    }
}
