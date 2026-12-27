package com.gachibook.audit.admin;

import static com.gachibook.audit.access.QAccessLog.accessLog;

import com.gachibook.audit.access.AccessActorType;
import com.gachibook.audit.access.AccessKind;
import com.gachibook.audit.access.AccessLog;
import com.gachibook.audit.access.AuditScreen;
import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.host.profile.HostConditions;
import com.querydsl.core.BooleanBuilder;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** 접근 기록의 조회 (012 FR-010, research R13) */
@Repository
@Transactional(readOnly = true)
public class AccessLogQuery {

    private static final String CREATED_AT = "createdAt";

    /**
     * 목록의 조건. 모두 생략할 수 있다. 날짜는 한국 시각이고 양 끝을 포함한다
     *
     * @param host 조회한 호스트. 숫자이면 회원 번호, 글이면 이름이나 활동명의 일부
     * @param target 정보가 보인 회원. 숫자이면 회원 번호, 글이면 이름이나 활동명의 일부
     */
    public record Condition(@DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to, AccessActorType actorType, Long operatorId,
            String host, AuditScreen screen, AccessKind kind, String target) {

        // 검색어에 이름이 있어 로그에 남지 않게 함 (012 FR-005)
        @Override
        public String toString() {
            return "Condition[가림]";
        }
    }

    private final JPAQueryFactory queries;
    private final Clock clock;

    public AccessLogQuery(EntityManager entityManager, Clock clock) {
        this.queries = new JPAQueryFactory(entityManager);
        this.clock = clock;
    }

    /** 접근 기록의 한 쪽 */
    public PageResponse<AccessLogItem> find(Condition condition, PageQuery page) {
        Pageable pageable = page.toPageable(Set.of(CREATED_AT), Sort.by(CREATED_AT).descending());
        boolean ascending = pageable.getSort().iterator().next().isAscending();
        Instant now = clock.instant();
        BooleanBuilder where = where(condition, now);
        List<AccessLog> logs = queries.selectFrom(accessLog).where(where)
                .orderBy(ascending ? accessLog.createdAt.asc() : accessLog.createdAt.desc(),
                        ascending ? accessLog.id.asc() : accessLog.id.desc())
                .offset(pageable.getOffset()).limit(pageable.getPageSize()).fetch();
        Long total = queries.select(accessLog.count()).from(accessLog).where(where).fetchOne();
        AuditMembers members = AuditMembers.read(queries, memberIds(logs), now);
        return PageResponse.from(new PageImpl<>(logs.stream().map(log -> AccessLogItem.of(log, members)).toList(),
                pageable, total == null ? 0 : total));
    }

    private static Set<Long> memberIds(List<AccessLog> logs) {
        Set<Long> ids = new HashSet<>();
        for (AccessLog log : logs) {
            ids.addAll(log.getSubjectMemberIds());
            if (log.getHostMemberId() != null) {
                ids.add(log.getHostMemberId());
            }
        }
        return ids;
    }

    private static BooleanBuilder where(Condition condition, Instant now) {
        BooleanBuilder where = new BooleanBuilder();
        if (condition.from() != null) {
            where.and(accessLog.createdAt.goe(HostConditions.startOf(condition.from())));
        }
        if (condition.to() != null) {
            where.and(accessLog.createdAt.lt(HostConditions.startOf(condition.to().plusDays(1))));
        }
        if (condition.actorType() != null) {
            where.and(accessLog.actorType.eq(condition.actorType()));
        }
        if (condition.operatorId() != null) {
            where.and(accessLog.operatorId.eq(condition.operatorId()));
        }
        if (condition.screen() != null) {
            where.and(accessLog.screen.eq(condition.screen().code()));
        }
        if (condition.kind() != null) {
            where.and(accessLog.kind.eq(condition.kind()));
        }
        if (condition.host() != null && !condition.host().isBlank()) {
            where.and(matches(condition.host(), accessLog.hostMemberId::eq, now));
        }
        if (condition.target() != null && !condition.target().isBlank()) {
            where.and(matches(condition.target(), AccessLogQuery::hasSubject, now));
        }
        return where;
    }

    private static BooleanExpression matches(String search,
            Function<Expression<Long>, BooleanExpression> related, Instant now) {
        if (!AuditMembers.isNumber(search)) {
            return AuditMembers.existsNamed(search, related::apply, now);
        }
        Long id = AuditMembers.idOf(search);
        return id == null ? Expressions.FALSE : related.apply(Expressions.constant(id));
    }

    private static BooleanExpression hasSubject(Expression<Long> memberId) {
        return Expressions.booleanTemplate("array_contains({0}, {1})", accessLog.subjectMemberIds, memberId);
    }
}
