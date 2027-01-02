package com.gachibook.booking.host;

import static com.gachibook.booking.core.QBooking.booking;
import static com.gachibook.member.account.QMember.member;
import static com.gachibook.program.QProgram.program;
import static com.gachibook.program.schedule.QProgramSchedule.programSchedule;

import com.gachibook.booking.core.Booking;
import com.gachibook.booking.core.BookingDeadlines;
import com.gachibook.booking.core.BookingDetailReader;
import com.gachibook.booking.core.BookingStatus;
import com.gachibook.booking.host.BookingFilterOptions.ProgramOption;
import com.gachibook.booking.host.BookingFilterOptions.ScheduleOption;
import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.common.response.ApiError;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.host.profile.HostConditions;
import com.gachibook.member.account.PhoneNumber;
import com.gachibook.program.Program;
import com.gachibook.program.schedule.ProgramSchedule;
import com.querydsl.core.BooleanBuilder;
import com.querydsl.core.Tuple;
import com.querydsl.core.types.OrderSpecifier;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.CaseBuilder;
import com.querydsl.core.types.dsl.DateTimeExpression;
import com.querydsl.core.types.dsl.DateTimePath;
import com.querydsl.core.types.dsl.NumberExpression;
import com.querydsl.jpa.JPAExpressions;
import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** 호스트의 예약 조회 (008 FR-012, H-07, H-08, research R11). 삭제한 프로그램의 예약도 보인다 */
@Repository
@Transactional(readOnly = true)
public class HostBookingQuery {

    private static final String FIRST_SESSION = "firstSessionStartAt";
    private static final String REQUESTED_AT = "requestedAt";
    private static final String REJECT_DUE_AT = "rejectDueAt";
    private static final Pattern DIGITS = Pattern.compile("[0-9]+");

    /** 기간의 기준 */
    public enum DateBasis {
        FIRST_SESSION, REQUESTED
    }

    /**
     * 목록의 조건. 모두 생략할 수 있다. 날짜는 한국 시각이고 양 끝을 포함한다
     *
     * @param status 하나라도 맞으면 나온다
     * @param dateBasis 기간을 보냈으면 필요하다
     * @param q 예약 번호, 예약자 이름, 연락처의 일부
     */
    public record Condition(Long programId, Long scheduleId, List<BookingStatus> status, DateBasis dateBasis,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to, String q) {

        public Condition {
            status = status == null ? List.of() : status;
        }

        // 검색어에 이름과 연락처가 있어 로그에 남지 않게 함 (012 FR-005)
        @Override
        public String toString() {
            return "Condition[가림]";
        }
    }

    private final JPAQueryFactory queries;
    private final BookingDetailReader details;
    private final Clock clock;

    public HostBookingQuery(EntityManager entityManager, BookingDetailReader details, Clock clock) {
        this.queries = new JPAQueryFactory(entityManager);
        this.details = details;
        this.clock = clock;
    }

    /** 자기 프로그램에 들어온 예약의 한 쪽 */
    public PageResponse<HostBookingItem> find(long hostMemberId, Condition condition, PageQuery page) {
        Sort defaultSort = condition.status().equals(List.of(BookingStatus.REQUESTED)) ? Sort.by(FIRST_SESSION).ascending()
                : Sort.by(REQUESTED_AT).descending();
        Pageable pageable = page.toPageable(Set.of(FIRST_SESSION, REQUESTED_AT, REJECT_DUE_AT), defaultSort);
        Sort.Order order = pageable.getSort().iterator().next();
        BooleanBuilder where = where(condition);
        Instant now = clock.instant();
        NumberExpression<Integer> sessionCount = programSchedule.sessions.size();
        List<HostBookingItem> items = hosted(queries.select(booking, program.content.title,
                        programSchedule.firstStartAt, programSchedule.lastStartAt, sessionCount, member.name,
                        member.phone), hostMemberId)
                .where(where)
                .orderBy(orderOf(order), booking.id.asc())
                .offset(pageable.getOffset()).limit(pageable.getPageSize())
                .fetch().stream()
                .map(row -> HostBookingItem.of(row.get(booking), row.get(program.content.title),
                        new BookingDeadlines(row.get(programSchedule.firstStartAt), row.get(programSchedule.lastStartAt)),
                        row.get(sessionCount), row.get(member.name), row.get(member.phone), now)).toList();
        Long total = hosted(queries.select(booking.count()), hostMemberId).where(where).fetchOne();
        return PageResponse.from(new PageImpl<>(items, pageable, total == null ? 0 : total));
    }

    // 008 H-07: 처리 기한은 신청됨에만 있으므로, 나머지는 방향과 관계없이 맨 뒤에 둠
    private static OrderSpecifier<Instant> orderOf(Sort.Order order) {
        DateTimeExpression<Instant> sorted = switch (order.getProperty()) {
            case FIRST_SESSION -> programSchedule.firstStartAt;
            case REJECT_DUE_AT -> new CaseBuilder().when(booking.status.eq(BookingStatus.REQUESTED))
                    .then(booking.rejectDueAt).otherwise((Instant) null);
            default -> booking.requestedAt;
        };
        return (order.isAscending() ? sorted.asc() : sorted.desc()).nullsLast();
    }

    /** 처리를 기다리는 신청의 수 */
    public long countPending(long hostMemberId) {
        Long count = hosted(queries.select(booking.count()), hostMemberId)
                .where(booking.status.eq(BookingStatus.REQUESTED)).fetchOne();
        return count == null ? 0 : count;
    }

    /**
     * 조건에서 고를 프로그램과 일정
     *
     * @param programId 일정을 볼 프로그램. 고르지 않았으면 null
     */
    public BookingFilterOptions getFilterOptions(long hostMemberId, Long programId) {
        List<ProgramOption> programs = queries.selectFrom(program)
                .where(program.hostMemberId.eq(hostMemberId), JPAExpressions.selectOne().from(booking)
                        .join(programSchedule).on(programSchedule.id.eq(booking.scheduleId))
                        .where(programSchedule.programId.eq(program.id)).exists())
                .orderBy(program.content.title.asc(), program.id.asc()).fetch().stream()
                .map(one -> new ProgramOption(one.getId(), one.getContent().getTitle(), one.isDeleted())).toList();
        return new BookingFilterOptions(programs,
                programId == null ? List.of() : schedulesOf(hostMemberId, programId));
    }

    private List<ScheduleOption> schedulesOf(long hostMemberId, long programId) {
        NumberExpression<Integer> sessionCount = programSchedule.sessions.size();
        return queries.select(programSchedule.id, programSchedule.firstStartAt, sessionCount,
                        programSchedule.cancelledAt)
                .from(programSchedule).join(program).on(program.id.eq(programSchedule.programId))
                .where(program.id.eq(programId), program.hostMemberId.eq(hostMemberId),
                        JPAExpressions.selectOne().from(booking)
                                .where(booking.scheduleId.eq(programSchedule.id)).exists())
                .orderBy(programSchedule.firstStartAt.desc(), programSchedule.id.desc()).fetch().stream()
                .map(row -> new ScheduleOption(row.get(programSchedule.id), row.get(programSchedule.firstStartAt),
                        row.get(sessionCount), row.get(programSchedule.cancelledAt) != null)).toList();
    }

    /** 자기 프로그램에 들어온 예약의 상세. 남의 예약은 없는 것과 같다 (001 FR-016) */
    public HostBookingDetail get(long hostMemberId, long id) {
        Tuple row = hosted(queries.select(booking, program, programSchedule, member.name, member.phone),
                hostMemberId).where(booking.id.eq(id)).fetchOne();
        if (row == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        Booking found = row.get(booking);
        Program booked = row.get(program);
        ProgramSchedule schedule = row.get(programSchedule);
        return HostBookingDetail.of(found, booked, schedule, details.findCoverUrl(booked), details.findReason(found),
                row.get(member.name), row.get(member.phone), clock.instant());
    }

    // 008 FR-012: 자기 프로그램의 예약만 보임. 조회마다 빠뜨리지 않게 여기서만 잇는다
    private static <T> JPAQuery<T> hosted(JPAQuery<T> query, long hostMemberId) {
        return query.from(booking)
                .join(programSchedule).on(programSchedule.id.eq(booking.scheduleId))
                .join(program).on(program.id.eq(programSchedule.programId)
                        .and(program.hostMemberId.eq(hostMemberId)))
                .join(member).on(member.id.eq(booking.memberId));
    }

    private static BooleanBuilder where(Condition condition) {
        BooleanBuilder where = new BooleanBuilder();
        if (condition.programId() != null) {
            where.and(program.id.eq(condition.programId()));
        }
        if (condition.scheduleId() != null) {
            where.and(programSchedule.id.eq(condition.scheduleId()));
        }
        if (!condition.status().isEmpty()) {
            where.and(booking.status.in(condition.status()));
        }
        if (condition.from() != null || condition.to() != null) {
            where.and(isWithin(condition));
        }
        if (condition.q() != null && !condition.q().isBlank()) {
            where.and(matches(condition.q().strip()));
        }
        return where;
    }

    private static BooleanBuilder isWithin(Condition condition) {
        if (condition.dateBasis() == null) {
            throw BusinessException.invalidFields(
                    List.of(new ApiError.FieldError("dateBasis", "기간의 기준을 골라 주세요.")));
        }
        DateTimePath<Instant> time = condition.dateBasis() == DateBasis.FIRST_SESSION ? programSchedule.firstStartAt
                : booking.requestedAt;
        BooleanBuilder within = new BooleanBuilder();
        if (condition.from() != null) {
            within.and(time.goe(HostConditions.startOf(condition.from())));
        }
        if (condition.to() != null) {
            within.and(time.lt(HostConditions.startOf(condition.to().plusDays(1))));
        }
        return within;
    }

    private static BooleanExpression matches(String q) {
        BooleanExpression found = booking.bookingNumber.containsIgnoreCase(q).or(member.name.contains(q));
        String phone = PhoneNumber.normalize(q);
        // 숫자가 아닌 검색어를 연락처에서 찾으면 "-"가 빈 글이 되어 모두 걸림
        return DIGITS.matcher(phone).matches() ? found.or(member.phone.contains(phone)) : found;
    }
}
