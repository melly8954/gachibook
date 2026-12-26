package com.gachibook.host.suspension;

import static com.gachibook.host.profile.QHost.host;
import static com.gachibook.host.suspension.QHostSuspension.hostSuspension;
import static com.gachibook.member.account.QMember.member;
import static com.gachibook.operator.account.QOperatorAccount.operatorAccount;
import static com.gachibook.program.QProgram.program;

import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.host.profile.Host;
import com.gachibook.host.profile.HostConditions;
import com.gachibook.host.profile.HostStatus;
import com.gachibook.host.review.HostReviewQuery;
import com.gachibook.host.suspension.HostDetail.SuspensionItem;
import com.gachibook.image.UploadedImages;
import com.gachibook.program.HostProgramItem;
import com.gachibook.program.ProgramStatus;
import com.querydsl.core.BooleanBuilder;
import com.querydsl.core.Tuple;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.ComparableExpressionBase;
import com.querydsl.jpa.JPAExpressions;
import com.querydsl.jpa.JPQLSubQuery;
import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** 운영자의 호스트 조회 (005 A-06, A-07, research R11) */
@Repository
@Transactional(readOnly = true)
public class HostAdminQuery {

    private static final String ACTIVITY_NAME = "activityName";
    private static final String APPROVED_AT = "approvedAt";

    // 행마다 따로 조회하지 않게 호스트와 한 번에 읽음 (006 research R13)
    private static final JPQLSubQuery<Long> PUBLIC_PROGRAMS = JPAExpressions.select(program.count()).from(program)
            .where(program.hostMemberId.eq(host.memberId), program.status.eq(ProgramStatus.PUBLIC));

    /**
     * 목록의 조건. 모두 생략할 수 있다. 날짜는 한국 시각이고 양 끝을 포함한다
     *
     * <p>활동명과 회원 이름을 나눠 받는 이유는 012 FR-002가 검색한 항목을 기록해야 하기 때문이다.
     */
    public record Condition(HostStatus status, String activityName, String memberName,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate approvedFrom,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate approvedTo) {
    }

    private final JPAQueryFactory queries;
    private final HostReviewQuery reviews;
    private final UploadedImages images;
    private final Clock clock;

    public HostAdminQuery(EntityManager entityManager, HostReviewQuery reviews, UploadedImages images, Clock clock) {
        this.queries = new JPAQueryFactory(entityManager);
        this.reviews = reviews;
        this.images = images;
        this.clock = clock;
    }

    /** 호스트의 한 쪽 */
    public PageResponse<HostSummary> find(Condition condition, PageQuery page) {
        Pageable pageable = page.toPageable(Set.of(ACTIVITY_NAME, APPROVED_AT), Sort.by(ACTIVITY_NAME));
        Sort.Order order = pageable.getSort().iterator().next();
        ComparableExpressionBase<?> sorted = order.getProperty().equals(APPROVED_AT) ? host.approvedAt
                : host.info.activityName;
        BooleanBuilder where = where(condition);
        List<HostSummary> items = withMember(queries.select(host, member.name, PUBLIC_PROGRAMS)).where(where)
                .orderBy(order.isAscending() ? sorted.asc() : sorted.desc(), host.id.asc())
                .offset(pageable.getOffset()).limit(pageable.getPageSize())
                .fetch().stream().map(row -> HostSummary.of(row.get(host), row.get(member.name), row.get(PUBLIC_PROGRAMS))).toList();
        Long total = withMember(queries.select(host.count())).where(where).fetchOne();
        return PageResponse.from(new PageImpl<>(items, pageable, total == null ? 0 : total));
    }

    /** 호스트 상세 */
    public HostDetail get(long memberId) {
        Tuple row = withMember(queries.select(host, member.name, PUBLIC_PROGRAMS)).where(host.memberId.eq(memberId))
                .fetchOne();
        if (row == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        Host found = row.get(host);
        return HostDetail.of(found, row.get(member.name), images.find(found.getProfileImageId()),
                suspensions(memberId), reviews.nameHistory(memberId), row.get(PUBLIC_PROGRAMS));
    }

    /** 호스트의 프로그램 한 쪽. 삭제 표시된 것은 빼고 등록일 최신순이다 (006 research R13) */
    public PageResponse<HostProgramItem> findPrograms(long memberId, PageQuery page) {
        Pageable pageable = page.toPageable(Set.of(), Sort.unsorted());
        if (withMember(queries.selectOne()).where(host.memberId.eq(memberId)).fetchFirst() == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        BooleanExpression where = program.hostMemberId.eq(memberId).and(program.deletedAt.isNull());
        List<HostProgramItem> items = queries.selectFrom(program).where(where)
                .orderBy(program.createdAt.desc(), program.id.desc())
                .offset(pageable.getOffset()).limit(pageable.getPageSize())
                .fetch().stream().map(HostProgramItem::of).toList();
        Long total = queries.select(program.count()).from(program).where(where).fetchOne();
        return PageResponse.from(new PageImpl<>(items, pageable, total == null ? 0 : total));
    }

    private List<SuspensionItem> suspensions(long memberId) {
        return queries.select(hostSuspension, operatorAccount.name).from(hostSuspension)
                .join(operatorAccount).on(operatorAccount.id.eq(hostSuspension.operatorId))
                .where(hostSuspension.memberId.eq(memberId)).orderBy(hostSuspension.id.desc()).fetch().stream()
                .map(row -> {
                    HostSuspension item = row.get(hostSuspension);
                    return new SuspensionItem(item.getAction(), item.getReason(), row.get(operatorAccount.name),
                            item.getCreatedAt());
                }).toList();
    }

    private <T> JPAQuery<T> withMember(JPAQuery<T> query) {
        return query.from(host).join(member)
                .on(member.id.eq(host.memberId).and(HostConditions.memberExists(clock.instant())));
    }

    private static BooleanBuilder where(Condition condition) {
        BooleanBuilder where = new BooleanBuilder();
        if (condition.status() != null) {
            where.and(host.status.eq(condition.status()));
        }
        if (condition.activityName() != null && !condition.activityName().isBlank()) {
            where.and(HostConditions.nameContains(host.info.activityName, condition.activityName()));
        }
        if (condition.memberName() != null && !condition.memberName().isBlank()) {
            where.and(member.name.contains(condition.memberName().strip()));
        }
        if (condition.approvedFrom() != null) {
            where.and(host.approvedAt.goe(HostConditions.startOf(condition.approvedFrom())));
        }
        if (condition.approvedTo() != null) {
            where.and(host.approvedAt.lt(HostConditions.startOf(condition.approvedTo().plusDays(1))));
        }
        return where;
    }
}
