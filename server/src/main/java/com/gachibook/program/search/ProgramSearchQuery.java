package com.gachibook.program.search;

import static com.gachibook.booking.core.QBooking.booking;
import static com.gachibook.host.profile.QHost.host;
import static com.gachibook.pricerange.QPriceRange.priceRange;
import static com.gachibook.program.QProgram.program;
import static com.gachibook.program.schedule.QProgramSchedule.programSchedule;

import com.gachibook.booking.core.BookingStatus;
import com.gachibook.common.search.SearchKeyword;
import com.gachibook.program.GuestVisibility;
import com.querydsl.core.BooleanBuilder;
import com.querydsl.core.Tuple;
import com.querydsl.core.types.OrderSpecifier;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.CaseBuilder;
import com.querydsl.core.types.dsl.DateTimeExpression;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.jpa.JPAExpressions;
import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** 손님 목록에 나올 프로그램 고르기 (007 research R2~R4) */
@Repository
@Transactional(readOnly = true)
class ProgramSearchQuery {

    private static final int SIDO_CODE_LENGTH = 2;

    /** @param nextCursor 더 없으면 null */
    record Found(List<Long> ids, String nextCursor) {
    }

    private final JPAQueryFactory queries;

    ProgramSearchQuery(EntityManager entityManager) {
        this.queries = new JPAQueryFactory(entityManager);
    }

    /** 조건에 맞는 프로그램의 한 쪽 */
    Found find(ProgramSearchCondition condition, Instant now) {
        DateTimeExpression<Instant> upcomingAt = programSchedule.firstStartAt.min();
        DateTimeExpression<Instant> bookableAt = new CaseBuilder().when(isBookable(now))
                .then(programSchedule.firstStartAt).otherwise((Instant) null).min();
        List<Tuple> rows = matching(queries.select(program.id, program.firstPublishedAt, program.content.price,
                        bookableAt, upcomingAt), condition, now)
                .groupBy(program.id, program.firstPublishedAt, program.content.price)
                .having(after(condition.cursor(), bookableAt, upcomingAt))
                .orderBy(orderOf(condition.sort(), bookableAt, upcomingAt))
                // 하나 더 읽어 다음 쪽이 있는지 확인
                .limit(condition.size() + 1L).fetch();
        List<Tuple> page = rows.subList(0, Math.min(condition.size(), rows.size()));
        String next = null;
        if (rows.size() > condition.size()) {
            Tuple last = page.getLast();
            next = cursorOf(condition.sort(), last, last.get(bookableAt), last.get(upcomingAt)).encode();
        }
        return new Found(page.stream().map(row -> row.get(program.id)).toList(), next);
    }

    /** 조건에 맞는 프로그램의 수 */
    long count(ProgramSearchCondition condition, Instant now) {
        Long total = matching(queries.select(program.id.countDistinct()), condition, now).fetchOne();
        return total == null ? 0 : total;
    }

    /** 신청 가능한 일정 전부. 서버 코드의 판단과 비교하는 테스트가 쓴다 */
    List<Long> findBookableScheduleIds(Instant now) {
        return queries.select(programSchedule.id).from(program)
                .join(programSchedule).on(GuestVisibility.isUpcoming(now))
                .where(isBookable(now)).fetch();
    }

    /**
     * 신청 가능한 일정인지 (007 research R1). {@link ScheduleView}의 OPEN과 같아야 한다
     *
     * <p>비교할 시각의 형식을 밝히지 않으면 이미 마감된 일정이 걸러지지 않는다 (007 research R2).
     */
    private static BooleanExpression isBookable(Instant now) {
        DateTimeExpression<Instant> closeAt = Expressions.dateTimeTemplate(Instant.class, "({0} - {1} hour)",
                programSchedule.firstStartAt, program.content.bookingCloseHours);
        // 008 FR-002: 활성 예약이 차지한 자리를 뺀 잔여석이 있어야 함. RemainingSeats와 같은 규칙
        return closeAt.gt(instant(now)).and(programSchedule.capacity.gt(
                JPAExpressions.select(booking.people.sumAggregate().coalesce(0)).from(booking)
                        .where(booking.scheduleId.eq(programSchedule.id), booking.status.in(BookingStatus.ACTIVE))));
    }

    /** 첫 회차가 그 기간에 드는지. 제한이 없으면 빈 조건이라 on에 바로 넘기지 않고 다른 조건에 and로 붙인다 */
    static BooleanBuilder isIn(SchedulePeriod period) {
        BooleanBuilder where = new BooleanBuilder();
        if (period.from() != null) {
            where.and(programSchedule.firstStartAt.goe(period.from()));
        }
        if (period.until() != null) {
            where.and(programSchedule.firstStartAt.lt(period.until()));
        }
        return where;
    }

    // 시작 전 일정과 조인하므로 GuestVisibility.all과 같은 프로그램만 남음
    private static <T> JPAQuery<T> matching(JPAQuery<T> query, ProgramSearchCondition condition, Instant now) {
        return query.from(program)
                .join(programSchedule).on(GuestVisibility.isUpcoming(now).and(isIn(condition.period())))
                .leftJoin(host).on(host.memberId.eq(program.hostMemberId))
                .where(GuestVisibility.exceptSchedule(), filter(condition),
                        condition.bookableOnly() ? isBookable(now) : null);
    }

    private static BooleanBuilder filter(ProgramSearchCondition condition) {
        BooleanBuilder where = new BooleanBuilder();
        condition.words().forEach(word -> where.and(contains(word)));
        if (!condition.categoryIds().isEmpty()) {
            where.and(program.content.categoryId.in(condition.categoryIds()));
        }
        if (condition.hostId() != null) {
            where.and(host.id.eq(condition.hostId()));
        }
        // 시·도 전체와 시·군·구는 하나의 지역 조건이라 어느 하나에만 들면 됨
        BooleanBuilder region = new BooleanBuilder();
        if (!condition.sidos().isEmpty()) {
            region.or(program.place.regionCode.substring(0, SIDO_CODE_LENGTH).in(condition.sidos()));
        }
        if (!condition.regionCodes().isEmpty()) {
            region.or(program.place.regionCode.in(condition.regionCodes()));
        }
        where.and(region);
        if (!condition.types().isEmpty()) {
            where.and(program.content.type.in(condition.types()));
        }
        if (!condition.levels().isEmpty()) {
            where.and(program.content.level.in(condition.levels()));
        }
        if (!condition.priceRangeIds().isEmpty()) {
            where.and(JPAExpressions.selectOne().from(priceRange)
                    .where(priceRange.id.in(condition.priceRangeIds()),
                            priceRange.lowerBound.loe(program.content.price),
                            priceRange.upperBound.isNull().or(priceRange.upperBound.gt(program.content.price)))
                    .exists());
        }
        return where;
    }

    private static BooleanExpression contains(String word) {
        // 제목과 소개는 자모가 나뉜 한글로 저장됐을 수 있음 (007 research R3)
        return SearchKeyword.normalized(program.content.title).containsIgnoreCase(word)
                .or(SearchKeyword.normalized(program.content.intro).containsIgnoreCase(word))
                .or(host.info.activityName.containsIgnoreCase(word));
    }

    private static OrderSpecifier<?>[] orderOf(ProgramSort sort, DateTimeExpression<Instant> bookableAt,
            DateTimeExpression<Instant> upcomingAt) {
        OrderSpecifier<?> latestId = program.id.desc();
        return switch (sort) {
            case SCHEDULE -> new OrderSpecifier<?>[] {bookableAt.asc().nullsLast(), upcomingAt.asc(), latestId};
            case PUBLISHED_AT -> new OrderSpecifier<?>[] {program.firstPublishedAt.desc(), latestId};
            case PRICE_ASC -> new OrderSpecifier<?>[] {program.content.price.asc(), latestId};
            case PRICE_DESC -> new OrderSpecifier<?>[] {program.content.price.desc(), latestId};
        };
    }

    private static BooleanExpression after(ProgramCursor cursor, DateTimeExpression<Instant> bookableAt,
            DateTimeExpression<Instant> upcomingAt) {
        if (cursor == null) {
            return null;
        }
        BooleanExpression nextId = program.id.lt(cursor.id());
        return switch (cursor.sort()) {
            case SCHEDULE -> cursor.bookable()
                    ? bookableAt.isNull().or(isAfter(bookableAt, cursor.time(), nextId))
                    : bookableAt.isNull().and(isAfter(upcomingAt, cursor.time(), nextId));
            case PUBLISHED_AT -> program.firstPublishedAt.lt(instant(cursor.time()))
                    .or(program.firstPublishedAt.eq(instant(cursor.time())).and(nextId));
            case PRICE_ASC -> program.content.price.gt(cursor.price())
                    .or(program.content.price.eq(cursor.price()).and(nextId));
            case PRICE_DESC -> program.content.price.lt(cursor.price())
                    .or(program.content.price.eq(cursor.price()).and(nextId));
        };
    }

    private static BooleanExpression isAfter(DateTimeExpression<Instant> value, Instant last,
            BooleanExpression nextId) {
        return value.gt(instant(last)).or(value.eq(instant(last)).and(nextId));
    }

    private static ProgramCursor cursorOf(ProgramSort sort, Tuple last, Instant bookableAt, Instant upcomingAt) {
        long id = last.get(program.id);
        return switch (sort) {
            case SCHEDULE -> bookableAt != null ? ProgramCursor.ofTime(sort, true, bookableAt, id)
                    : ProgramCursor.ofTime(sort, false, upcomingAt, id);
            case PUBLISHED_AT -> ProgramCursor.ofTime(sort, true, last.get(program.firstPublishedAt), id);
            case PRICE_ASC, PRICE_DESC -> ProgramCursor.ofPrice(sort, last.get(program.content.price), id);
        };
    }

    private static DateTimeExpression<Instant> instant(Instant value) {
        return Expressions.dateTimeTemplate(Instant.class, "cast({0} as Instant)", value);
    }
}
