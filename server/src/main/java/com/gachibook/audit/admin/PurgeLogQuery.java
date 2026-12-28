package com.gachibook.audit.admin;

import static com.gachibook.audit.purge.QPurgeLog.purgeLog;

import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.host.profile.HostConditions;
import com.querydsl.core.BooleanBuilder;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** 파기 기록의 조회. 지운 회원은 이름이 없어 회원 번호로만 찾는다 (012 FR-010) */
@Repository
@Transactional(readOnly = true)
public class PurgeLogQuery {

    private static final String CREATED_AT = "createdAt";

    /** 목록의 조건. 모두 생략할 수 있다. 날짜는 한국 시각이고 양 끝을 포함한다 */
    public record Condition(@DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to, Long memberId) {
    }

    private final JPAQueryFactory queries;

    public PurgeLogQuery(EntityManager entityManager) {
        this.queries = new JPAQueryFactory(entityManager);
    }

    /** 파기 기록의 한 쪽 */
    public PageResponse<PurgeLogItem> find(Condition condition, PageQuery page) {
        Pageable pageable = page.toPageable(Set.of(CREATED_AT), Sort.by(CREATED_AT).descending());
        boolean ascending = pageable.getSort().iterator().next().isAscending();
        BooleanBuilder where = where(condition);
        List<PurgeLogItem> items = queries.selectFrom(purgeLog).where(where)
                .orderBy(ascending ? purgeLog.createdAt.asc() : purgeLog.createdAt.desc(),
                        ascending ? purgeLog.id.asc() : purgeLog.id.desc())
                .offset(pageable.getOffset()).limit(pageable.getPageSize()).fetch().stream().map(PurgeLogItem::of)
                .toList();
        Long total = queries.select(purgeLog.count()).from(purgeLog).where(where).fetchOne();
        return PageResponse.from(new PageImpl<>(items, pageable, total == null ? 0 : total));
    }

    private static BooleanBuilder where(Condition condition) {
        BooleanBuilder where = new BooleanBuilder();
        if (condition.from() != null) {
            where.and(purgeLog.createdAt.goe(HostConditions.startOf(condition.from())));
        }
        if (condition.to() != null) {
            where.and(purgeLog.createdAt.lt(HostConditions.startOf(condition.to().plusDays(1))));
        }
        if (condition.memberId() != null) {
            where.and(purgeLog.memberId.eq(condition.memberId()));
        }
        return where;
    }
}
