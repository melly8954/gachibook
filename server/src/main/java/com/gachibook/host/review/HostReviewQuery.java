package com.gachibook.host.review;

import static com.gachibook.host.review.QHostReview.hostReview;
import static com.gachibook.member.account.QMember.member;

import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.common.time.ClockConfig;
import com.gachibook.host.profile.ActivityName;
import com.gachibook.member.account.MemberStatus;
import com.querydsl.core.BooleanBuilder;
import com.querydsl.core.Tuple;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.StringExpression;
import com.querydsl.core.types.dsl.StringPath;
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

/** 운영자의 심사 조회 (005 A-04, A-05, research R11) */
@Repository
@Transactional(readOnly = true)
public class HostReviewQuery {

    private static final String REQUESTED_AT = "requestedAt";

    /** 상태 조건. 생략하면 심사 중만 본다 */
    public enum StatusFilter {
        PENDING, APPROVED, REJECTED, ALL
    }

    /** 목록의 조건. 모두 생략할 수 있다. 날짜는 한국 시각이고 양 끝을 포함한다 */
    public record Condition(ReviewType type, StatusFilter status,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate requestedFrom,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate requestedTo,
            String activityName) {
    }

    private final JPAQueryFactory queries;
    private final Clock clock;

    public HostReviewQuery(EntityManager entityManager, Clock clock) {
        this.queries = new JPAQueryFactory(entityManager);
        this.clock = clock;
    }

    /** 심사 요청의 한 쪽 */
    public PageResponse<HostReviewSummary> find(Condition condition, PageQuery page) {
        Pageable pageable = page.toPageable(Set.of(REQUESTED_AT), Sort.by(REQUESTED_AT));
        boolean ascending = pageable.getSort().getOrderFor(REQUESTED_AT).isAscending();
        BooleanBuilder where = where(condition);
        List<HostReviewSummary> items = withMember(queries.select(hostReview, member.name)).where(where)
                .orderBy(ascending ? hostReview.requestedAt.asc() : hostReview.requestedAt.desc(),
                        hostReview.id.asc())
                .offset(pageable.getOffset()).limit(pageable.getPageSize())
                .fetch().stream()
                .map(row -> HostReviewSummary.of(row.get(hostReview), row.get(member.name))).toList();
        Long total = withMember(queries.select(hostReview.count())).where(where).fetchOne();
        return PageResponse.from(new PageImpl<>(items, pageable, total == null ? 0 : total));
    }

    /** 심사를 기다리는 요청 수. 두 종류를 더한다 */
    public long countPending() {
        Long count = withMember(queries.select(hostReview.count()))
                .where(hostReview.status.eq(ReviewStatus.PENDING)).fetchOne();
        return count == null ? 0 : count;
    }

    /** 심사 상세 */
    public HostReviewDetail get(long id) {
        Tuple row = withMember(queries.select(hostReview, member.name)).where(hostReview.id.eq(id)).fetchOne();
        if (row == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        return HostReviewDetail.of(row.get(hostReview), row.get(member.name));
    }

    // 삭제 예정 시각이 지난 회원은 예약 작업이 지우기 전이어도 없는 것으로 봄 (004 research R8)
    private <T> JPAQuery<T> withMember(JPAQuery<T> query) {
        return query.from(hostReview).join(member).on(member.id.eq(hostReview.memberId)
                .and(member.status.eq(MemberStatus.ACTIVE).or(member.deletionScheduledAt.gt(clock.instant()))));
    }

    private static BooleanBuilder where(Condition condition) {
        BooleanBuilder where = new BooleanBuilder();
        if (condition.type() != null) {
            where.and(hostReview.type.eq(condition.type()));
        }
        switch (condition.status() == null ? StatusFilter.PENDING : condition.status()) {
            case PENDING -> where.and(hostReview.status.eq(ReviewStatus.PENDING));
            case APPROVED -> where.and(hostReview.status.eq(ReviewStatus.APPROVED));
            case REJECTED -> where.and(hostReview.status.eq(ReviewStatus.REJECTED));
            case ALL -> { }
        }
        if (condition.requestedFrom() != null) {
            where.and(hostReview.requestedAt.goe(startOf(condition.requestedFrom())));
        }
        if (condition.requestedTo() != null) {
            where.and(hostReview.requestedAt.lt(startOf(condition.requestedTo().plusDays(1))));
        }
        if (condition.activityName() != null && !condition.activityName().isBlank()) {
            where.and(nameContains(ActivityName.keyOf(condition.activityName())));
        }
        return where;
    }

    private static Instant startOf(LocalDate date) {
        return date.atStartOfDay(ClockConfig.KST).toInstant();
    }

    private static BooleanExpression nameContains(String key) {
        return key(hostReview.info.activityName).contains(key)
                .or(key(hostReview.previousActivityName).contains(key));
    }

    // 활동명 열은 정렬 때문에 "C" 규칙을 쓰는데, 이 규칙의 lower는 영문만 바꿔 서버의 비교용 값과 달라짐
    private static StringExpression key(StringPath name) {
        return Expressions.stringTemplate("lower(collate(replace({0}, ' ', '') as pg_unicode_fast))", name);
    }
}
