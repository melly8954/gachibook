package com.gachibook.operator.account;

import static com.gachibook.operator.account.QOperatorAccount.operatorAccount;

import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.common.response.ApiError;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.security.Role;
import com.querydsl.core.BooleanBuilder;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** 운영자 계정 목록 조회 (002 A-23) */
@Repository
@Transactional(readOnly = true)
public class OperatorAccountQuery {

    private static final String ONLY_SORT = "name,asc";

    /** 목록의 조건. 모두 생략할 수 있다 */
    public record Condition(Role role, Boolean active, String keyword) {
    }

    private final JPAQueryFactory queries;

    public OperatorAccountQuery(EntityManager entityManager) {
        this.queries = new JPAQueryFactory(entityManager);
    }

    /** 이름 가나다순의 한 쪽. 이름이 같으면 ID 순서다 */
    public PageResponse<OperatorSummary> find(Condition condition, PageQuery page) {
        Pageable pageable = pageable(page);
        BooleanBuilder where = where(condition);
        List<OperatorSummary> items = queries.selectFrom(operatorAccount).where(where)
                .orderBy(operatorAccount.name.asc(), operatorAccount.id.asc())
                .offset(pageable.getOffset()).limit(pageable.getPageSize())
                .fetch().stream().map(OperatorSummary::from).toList();
        Long total = queries.select(operatorAccount.count()).from(operatorAccount).where(where).fetchOne();
        return PageResponse.from(new PageImpl<>(items, pageable, total == null ? 0 : total));
    }

    // 공통 도구는 항목마다 오름차순과 내림차순을 모두 허용하므로, 하나뿐인 정렬은 생략한 것으로 바꿔 넘김
    private static Pageable pageable(PageQuery page) {
        String sort = ONLY_SORT.equals(page.sort()) ? null : page.sort();
        return new PageQuery(page.page(), page.size(), sort).toPageable(Set.of(), Sort.by("name", "id"));
    }

    private static BooleanBuilder where(Condition condition) {
        BooleanBuilder where = new BooleanBuilder();
        if (condition.role() != null) {
            where.and(hasRole(condition.role()));
        }
        if (condition.active() != null) {
            where.and(operatorAccount.active.eq(condition.active()));
        }
        if (condition.keyword() != null && !condition.keyword().isBlank()) {
            String keyword = condition.keyword().strip();
            where.and(operatorAccount.name.containsIgnoreCase(keyword)
                    .or(operatorAccount.email.containsIgnoreCase(keyword)));
        }
        return where;
    }

    private static BooleanExpression hasRole(Role role) {
        return switch (role) {
            case SUPER_ADMIN -> operatorAccount.roleSuperAdmin.isTrue();
            case OPERATIONS -> operatorAccount.roleOperations.isTrue();
            case CONTENT -> operatorAccount.roleContent.isTrue();
            case CUSTOMER, HOST -> throw BusinessException.invalidFields(
                    List.of(new ApiError.FieldError("role", "운영자의 역할이 아닙니다.")));
        };
    }
}
