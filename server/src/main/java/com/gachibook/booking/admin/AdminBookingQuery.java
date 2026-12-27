package com.gachibook.booking.admin;

import static com.gachibook.booking.core.QBooking.booking;
import static com.gachibook.booking.core.QBookingHistory.bookingHistory;
import static com.gachibook.host.profile.QHost.host;
import static com.gachibook.member.account.QMember.member;
import static com.gachibook.program.QProgram.program;
import static com.gachibook.program.schedule.QProgramSchedule.programSchedule;

import com.gachibook.booking.admin.AdminBookingDetail.BookingHost;
import com.gachibook.booking.core.Booking;
import com.gachibook.booking.core.BookingDetailReader;
import com.gachibook.booking.core.BookingHistory;
import com.gachibook.booking.core.BookingStatus;
import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.common.response.ApiError;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.host.profile.HostConditions;
import com.gachibook.member.account.PhoneNumber;
import com.gachibook.member.account.QMember;
import com.gachibook.program.Program;
import com.querydsl.core.BooleanBuilder;
import com.querydsl.core.Tuple;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.DateTimePath;
import com.querydsl.core.types.dsl.NumberExpression;
import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * 운영자의 예약 조회 (011 FR-001, A-12, A-13, research R4)
 *
 * <p>호스트 센터의 조회식은 자기 것만 읽게 묶여 있으므로 함께 쓰지 않는다.
 */
@Repository
@Transactional(readOnly = true)
public class AdminBookingQuery {

    private static final String FIRST_SESSION = "firstSessionStartAt";
    private static final String REQUESTED_AT = "requestedAt";
    private static final QMember hostMember = new QMember("hostMember");

    /** 기간의 기준 */
    public enum DateBasis {
        FIRST_SESSION, REQUESTED
    }

    /**
     * 목록의 조건. 모두 생략할 수 있다. 날짜는 한국 시각이고 양 끝을 포함한다
     *
     * <p>번호, 이름, 연락처를 나눠 받는 이유는 012 FR-002가 검색한 항목을 기록해야 하기 때문이다.
     *
     * @param dateBasis 기간을 보냈으면 필요하다
     */
    public record Condition(String activityName, String programTitle, BookingStatus status, DateBasis dateBasis,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to, String bookingNumber, String guestName,
            String guestPhone) {

        // 검색어에 이름과 연락처가 있어 로그에 남지 않게 함 (012 FR-005)
        @Override
        public String toString() {
            return "Condition[가림]";
        }
    }

    /** 내려받을 행. 가리기 전의 값이고 탈퇴한 회원의 것은 null이다 */
    record ExportRow(String bookingNumber, String programTitle, String hostActivityName, Instant firstSessionStartAt,
            String guestName, String guestPhone, int people, BookingStatus status, Instant requestedAt) {

        // 개인정보가 로그에 남지 않게 함 (012 FR-005)
        @Override
        public String toString() {
            return "ExportRow[가림]";
        }
    }

    private final JPAQueryFactory queries;
    private final BookingDetailReader details;
    private final Clock clock;

    public AdminBookingQuery(EntityManager entityManager, BookingDetailReader details, Clock clock) {
        this.queries = new JPAQueryFactory(entityManager);
        this.details = details;
        this.clock = clock;
    }

    /** 모든 호스트의 예약 한 쪽 */
    PageResponse<AdminBookingItem> find(Condition condition, PageQuery page) {
        Pageable pageable = page.toPageable(Set.of(FIRST_SESSION, REQUESTED_AT), Sort.by(REQUESTED_AT).descending());
        Sort.Order order = pageable.getSort().iterator().next();
        DateTimePath<Instant> sorted = order.getProperty().equals(FIRST_SESSION) ? programSchedule.firstStartAt
                : booking.requestedAt;
        BooleanBuilder where = where(condition);
        NumberExpression<Integer> sessionCount = programSchedule.sessions.size();

        List<AdminBookingItem> items = withPeople(queries.select(booking, program, host.info.activityName,
                programSchedule.firstStartAt, sessionCount, member.name, member.phone))
                .where(where)
                .orderBy(order.isAscending() ? sorted.asc() : sorted.desc(), booking.id.asc())
                .offset(pageable.getOffset()).limit(pageable.getPageSize())
                .fetch().stream()
                .map(row -> AdminBookingItem.of(row.get(booking), row.get(program), row.get(host.info.activityName),
                        row.get(programSchedule.firstStartAt), row.get(sessionCount), row.get(member.name),
                        row.get(member.phone))).toList();
        Long total = withPeople(queries.select(booking.count())).where(where).fetchOne();
        return PageResponse.from(new PageImpl<>(items, pageable, total == null ? 0 : total));
    }

    /** 내려받을 예약. 순서는 목록의 처음 정렬이다 (011 FR-005) */
    List<ExportRow> findForExport(Condition condition, int limit) {
        return withPeople(queries.select(booking.bookingNumber, program.content.title, host.info.activityName,
                programSchedule.firstStartAt, member.name, member.phone, booking.people, booking.status,
                booking.requestedAt))
                .where(where(condition)).orderBy(booking.requestedAt.desc(), booking.id.asc()).limit(limit)
                .fetch().stream()
                .map(row -> new ExportRow(row.get(booking.bookingNumber), row.get(program.content.title),
                        row.get(host.info.activityName), row.get(programSchedule.firstStartAt), row.get(member.name),
                        row.get(member.phone), row.get(booking.people), row.get(booking.status),
                        row.get(booking.requestedAt)))
                .toList();
    }

    /** 예약 상세 */
    AdminBookingDetail get(long id) {
        Tuple row = withPeople(queries.select(booking, program, programSchedule, member, hostMember.id,
                host.info.activityName)).where(booking.id.eq(id)).fetchOne();
        if (row == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        Booking found = row.get(booking);
        Program booked = row.get(program);
        String activityName = row.get(host.info.activityName);
        // 같은 예약의 이력은 ID 순서
        List<BookingHistory> histories = queries.selectFrom(bookingHistory).where(bookingHistory.bookingId.eq(id))
                .orderBy(bookingHistory.id.desc()).fetch();
        return AdminBookingDetail.of(found, booked, row.get(programSchedule), details.findCoverUrl(booked),
                details.findReason(found),
                activityName == null ? null : new BookingHost(row.get(hostMember.id), activityName), row.get(member),
                histories);
    }

    /** 회원이 손님으로 한 예약 한 쪽. 신청 최신순이다 */
    public PageResponse<MemberBookingItem> findOfMember(long memberId, PageQuery page) {
        Pageable pageable = page.toPageable(Set.of(), Sort.unsorted());
        BooleanExpression where = booking.memberId.eq(memberId);
        NumberExpression<Integer> sessionCount = programSchedule.sessions.size();
        List<MemberBookingItem> items = withProgram(
                queries.select(booking, program, programSchedule.firstStartAt, sessionCount)).where(where)
                .orderBy(booking.requestedAt.desc(), booking.id.asc())
                .offset(pageable.getOffset()).limit(pageable.getPageSize())
                .fetch().stream()
                .map(row -> MemberBookingItem.of(row.get(booking), row.get(program),
                        row.get(programSchedule.firstStartAt), row.get(sessionCount))).toList();
        Long total = queries.select(booking.count()).from(booking).where(where).fetchOne();
        return PageResponse.from(new PageImpl<>(items, pageable, total == null ? 0 : total));
    }

    private static <T> JPAQuery<T> withProgram(JPAQuery<T> query) {
        return query.from(booking)
                .join(programSchedule).on(programSchedule.id.eq(booking.scheduleId))
                .join(program).on(program.id.eq(programSchedule.programId));
    }

    // 011 research R5: 탈퇴한 회원의 정보는 지워지기 전이어도 보이거나 찾아지지 않음
    private <T> JPAQuery<T> withPeople(JPAQuery<T> query) {
        Instant now = clock.instant();
        return withProgram(query)
                .leftJoin(member).on(member.id.eq(booking.memberId).and(HostConditions.memberExists(now)))
                .leftJoin(hostMember).on(hostMember.id.eq(program.hostMemberId)
                        .and(HostConditions.memberExists(hostMember, now)))
                .leftJoin(host).on(host.memberId.eq(hostMember.id));
    }

    private static BooleanBuilder where(Condition condition) {
        BooleanBuilder where = new BooleanBuilder();
        if (hasText(condition.activityName())) {
            where.and(HostConditions.nameContains(host.info.activityName, condition.activityName()));
        }
        if (hasText(condition.programTitle())) {
            where.and(program.content.title.containsIgnoreCase(condition.programTitle().strip()));
        }
        if (condition.status() != null) {
            where.and(booking.status.eq(condition.status()));
        }
        if (condition.from() != null || condition.to() != null) {
            where.and(isWithin(condition));
        }
        if (hasText(condition.bookingNumber())) {
            where.and(booking.bookingNumber.containsIgnoreCase(condition.bookingNumber().strip()));
        }
        if (hasText(condition.guestName())) {
            where.and(member.name.contains(condition.guestName().strip()));
        }
        if (hasText(condition.guestPhone())) {
            String phone = PhoneNumber.normalize(condition.guestPhone());
            // "-"만 보내면 빈 글이 되어 모두 걸리므로, 저장된 숫자에 없는 원래 글로 찾아 결과를 비움
            where.and(member.phone.contains(phone.isEmpty() ? condition.guestPhone().strip() : phone));
        }
        return where;
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static BooleanBuilder isWithin(Condition condition) {
        if (condition.dateBasis() == null) {
            throw BusinessException.invalidFields(
                    List.of(new ApiError.FieldError("dateBasis", "기간의 기준을 골라 주십시오.")));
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
}
