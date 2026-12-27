package com.gachibook.audit.admin;

import static com.gachibook.audit.action.QAuditLog.auditLog;
import static com.gachibook.host.profile.QHost.host;
import static com.gachibook.member.account.QMember.member;
import static com.gachibook.operator.account.QOperatorAccount.operatorAccount;

import com.gachibook.audit.action.AuditAction;
import com.gachibook.audit.action.AuditLog;
import com.gachibook.audit.action.AuditLogRepository;
import com.gachibook.audit.action.AuditTargetType;
import com.gachibook.audit.admin.AuditFilterOptions.AuditOperator;
import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.host.profile.HostConditions;
import com.querydsl.core.BooleanBuilder;
import com.querydsl.core.Tuple;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.Expressions;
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

/** 작업 기록의 조회 (012 FR-010, research R13) */
@Repository
@Transactional(readOnly = true)
public class AuditLogQuery {

    private static final String CREATED_AT = "createdAt";
    // 목록에는 전후 값을 싣지 않으므로 비웠는지만 읽음
    private static final BooleanExpression ERASED =
            Expressions.booleanTemplate("({0} is null)", auditLog.changes);

    /**
     * 목록의 조건. 모두 생략할 수 있다. 날짜는 한국 시각이고 양 끝을 포함한다
     *
     * @param target 숫자이면 회원 번호이거나 대상 이름의 일부, 글이면 대상 이름이나 회원 이름이나 활동명의 일부
     */
    public record Condition(@DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to, Long operatorId, AuditAction action,
            String target) {

        // 검색어에 이름이 있어 로그에 남지 않게 함 (012 FR-005)
        @Override
        public String toString() {
            return "Condition[가림]";
        }
    }

    private final JPAQueryFactory queries;
    private final AuditLogRepository logs;
    private final Clock clock;

    public AuditLogQuery(EntityManager entityManager, AuditLogRepository logs, Clock clock) {
        this.queries = new JPAQueryFactory(entityManager);
        this.logs = logs;
        this.clock = clock;
    }

    /** 작업 기록의 한 쪽 */
    public PageResponse<AuditLogItem> find(Condition condition, PageQuery page) {
        Pageable pageable = page.toPageable(Set.of(CREATED_AT), Sort.by(CREATED_AT).descending());
        boolean ascending = pageable.getSort().iterator().next().isAscending();
        BooleanBuilder where = where(condition);
        List<AuditLogItem> items = withMember(queries.select(auditLog.id, auditLog.createdAt, auditLog.operatorId,
                auditLog.operatorName, auditLog.operatorEmail, auditLog.action, auditLog.targetType, auditLog.targetId,
                auditLog.targetName, auditLog.reason, auditLog.clientAddress, ERASED, member.name,
                host.info.activityName)).where(where)
                .orderBy(ascending ? auditLog.createdAt.asc() : auditLog.createdAt.desc(),
                        ascending ? auditLog.id.asc() : auditLog.id.desc())
                .offset(pageable.getOffset()).limit(pageable.getPageSize())
                .fetch().stream().map(AuditLogQuery::toItem).toList();
        Long total = withMember(queries.select(auditLog.count())).where(where).fetchOne();
        return PageResponse.from(new PageImpl<>(items, pageable, total == null ? 0 : total));
    }

    /** 기록 하나의 전후 값 */
    public AuditLogChanges getChanges(long id) {
        AuditLog log = logs.findById(id).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        return AuditLogChanges.of(log.getChanges());
    }

    /** 조건에서 고를 값 */
    public AuditFilterOptions getFilterOptions() {
        return new AuditFilterOptions(queries.selectFrom(operatorAccount)
                .orderBy(operatorAccount.name.asc(), operatorAccount.id.asc()).fetch().stream()
                .map(account -> new AuditOperator(account.getId(), account.getName(), account.getEmail(),
                        account.isActive())).toList());
    }

    private static AuditLogItem toItem(Tuple row) {
        AuditTargetType type = row.get(auditLog.targetType);
        Long targetId = row.get(auditLog.targetId);
        AuditMember target = type == AuditTargetType.HOST
                ? new AuditMember(targetId, row.get(member.name), row.get(host.info.activityName)) : null;
        return new AuditLogItem(row.get(auditLog.id), row.get(auditLog.createdAt), row.get(auditLog.operatorId),
                row.get(auditLog.operatorName), row.get(auditLog.operatorEmail), row.get(auditLog.action), type,
                targetId, row.get(auditLog.targetName), target, row.get(auditLog.reason),
                Boolean.TRUE.equals(row.get(ERASED)), row.get(auditLog.clientAddress));
    }

    // 012 FR-009: 삭제 예정 시각이 지난 회원은 번호로만 보이고 이름으로 찾을 수도 없음
    private <T> JPAQuery<T> withMember(JPAQuery<T> query) {
        return query.from(auditLog)
                .leftJoin(member).on(member.id.eq(auditLog.memberId)
                        .and(HostConditions.memberExists(clock.instant())))
                .leftJoin(host).on(host.memberId.eq(member.id));
    }

    private static BooleanBuilder where(Condition condition) {
        BooleanBuilder where = new BooleanBuilder();
        if (condition.from() != null) {
            where.and(auditLog.createdAt.goe(HostConditions.startOf(condition.from())));
        }
        if (condition.to() != null) {
            where.and(auditLog.createdAt.lt(HostConditions.startOf(condition.to().plusDays(1))));
        }
        if (condition.operatorId() != null) {
            where.and(auditLog.operatorId.eq(condition.operatorId()));
        }
        if (condition.action() != null) {
            where.and(auditLog.action.eq(condition.action()));
        }
        if (condition.target() != null && !condition.target().isBlank()) {
            where.and(hasTarget(condition.target().strip()));
        }
        return where;
    }

    private static BooleanExpression hasTarget(String target) {
        BooleanExpression named = auditLog.targetName.contains(target);
        if (AuditMembers.isNumber(target)) {
            Long id = AuditMembers.idOf(target);
            return id == null ? named : named.or(auditLog.memberId.eq(id));
        }
        return named.or(member.name.contains(target)).or(HostConditions.nameContains(host.info.activityName, target));
    }
}
