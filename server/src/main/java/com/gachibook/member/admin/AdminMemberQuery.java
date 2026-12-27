package com.gachibook.member.admin;

import static com.gachibook.host.profile.QHost.host;
import static com.gachibook.member.account.QMember.member;
import static com.gachibook.terms.QTermsConsent.termsConsent;
import static com.gachibook.terms.QTermsVersion.termsVersion;

import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.host.profile.HostConditions;
import com.gachibook.host.profile.HostStatus;
import com.gachibook.host.review.HostApplicationService;
import com.gachibook.member.account.Member;
import com.gachibook.member.admin.AdminMemberDetail.MemberConsent;
import com.querydsl.core.BooleanBuilder;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.JPAExpressions;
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

/** 운영자의 회원 조회. 활성 회원과 탈퇴 유예 중인 회원만 있다 (011 FR-003, A-08, A-09, research R4, R5) */
@Repository
@Transactional(readOnly = true)
public class AdminMemberQuery {

    private static final String NAME = "name";

    /**
     * 목록의 조건. 모두 생략할 수 있다. 날짜는 한국 시각이고 양 끝을 포함한다
     *
     * <p>이름과 이메일을 나눠 받는 이유는 012 FR-002가 검색한 항목을 기록해야 하기 때문이다.
     */
    public record Condition(String name, String email,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate joinedFrom,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate joinedTo, Boolean host,
            AdminMemberStatus status) {

        // 검색어가 로그에 남지 않게 함 (012 FR-005)
        @Override
        public String toString() {
            return "Condition[가림]";
        }
    }

    /** 내려받을 행. 가리기 전의 값이다 */
    record ExportRow(String name, String email, String phone, Instant joinedAt, boolean host,
            AdminMemberStatus status, Instant deletionScheduledAt) {

        // 개인정보가 로그에 남지 않게 함 (012 FR-005)
        @Override
        public String toString() {
            return "ExportRow[가림]";
        }
    }

    private final JPAQueryFactory queries;
    private final HostApplicationService applications;
    private final Clock clock;

    public AdminMemberQuery(EntityManager entityManager, HostApplicationService applications, Clock clock) {
        this.queries = new JPAQueryFactory(entityManager);
        this.applications = applications;
        this.clock = clock;
    }

    /** 회원의 한 쪽 */
    public PageResponse<AdminMemberItem> find(Condition condition, PageQuery page) {
        Pageable pageable = page.toPageable(Set.of(NAME), Sort.by(NAME));
        boolean ascending = pageable.getSort().getOrderFor(NAME).isAscending();
        BooleanBuilder where = where(condition);
        // host는 회원마다 하나뿐이라 행이 늘지 않음
        List<AdminMemberItem> items = queries.select(member, host.status).from(member)
                .leftJoin(host).on(host.memberId.eq(member.id)).where(where)
                .orderBy(ascending ? member.name.asc() : member.name.desc(), member.id.asc())
                .offset(pageable.getOffset()).limit(pageable.getPageSize())
                .fetch().stream()
                .map(row -> AdminMemberItem.of(row.get(member), isHost(row.get(host.status)))).toList();
        Long total = queries.select(member.count()).from(member).where(where).fetchOne();
        return PageResponse.from(new PageImpl<>(items, pageable, total == null ? 0 : total));
    }

    /** 내려받을 회원. 순서는 목록의 처음 정렬이다 (011 FR-005) */
    List<ExportRow> findForExport(Condition condition, int limit) {
        return queries.select(member.name, member.email, member.phone, member.createdAt, host.status, member.status,
                        member.deletionScheduledAt)
                .from(member).leftJoin(host).on(host.memberId.eq(member.id)).where(where(condition))
                .orderBy(member.name.asc(), member.id.asc()).limit(limit)
                .fetch().stream()
                .map(row -> new ExportRow(row.get(member.name), row.get(member.email), row.get(member.phone),
                        row.get(member.createdAt), isHost(row.get(host.status)),
                        AdminMemberStatus.of(row.get(member.status)), row.get(member.deletionScheduledAt)))
                .toList();
    }

    /** 회원 상세 */
    public AdminMemberDetail get(long memberId) {
        Member found = queries.selectFrom(member).where(exists(memberId)).fetchOne();
        if (found == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        boolean hostRecorded = queries.selectOne().from(host).where(host.memberId.eq(memberId)).fetchFirst() != null;
        return AdminMemberDetail.of(found, applications.get(memberId).state(), hostRecorded, consentsOf(memberId));
    }

    /** 회원에 딸린 것을 보기 전의 확인. 탈퇴한 회원은 없는 것과 같다 */
    void requireExists(long memberId) {
        if (queries.selectOne().from(member).where(exists(memberId)).fetchFirst() == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
    }

    private List<MemberConsent> consentsOf(long memberId) {
        return queries.select(termsVersion.type, termsVersion.versionNo, termsConsent.createdAt).from(termsConsent)
                .join(termsVersion).on(termsVersion.id.eq(termsConsent.termsVersionId))
                .where(termsConsent.memberId.eq(memberId))
                .orderBy(termsConsent.createdAt.desc(), termsConsent.id.desc()).fetch().stream()
                .map(row -> new MemberConsent(row.get(termsVersion.type), row.get(termsVersion.versionNo),
                        row.get(termsConsent.createdAt))).toList();
    }

    private BooleanExpression exists(long memberId) {
        return member.id.eq(memberId).and(HostConditions.memberExists(clock.instant()));
    }

    // 011 research R5: 그만둔 호스트는 호스트가 아님
    private static boolean isHost(HostStatus status) {
        return status == HostStatus.ACTIVE || status == HostStatus.SUSPENDED;
    }

    private BooleanBuilder where(Condition condition) {
        BooleanBuilder where = new BooleanBuilder(HostConditions.memberExists(clock.instant()));
        if (condition.name() != null && !condition.name().isBlank()) {
            where.and(member.name.contains(condition.name().strip()));
        }
        if (condition.email() != null && !condition.email().isBlank()) {
            where.and(member.email.containsIgnoreCase(condition.email().strip()));
        }
        if (condition.joinedFrom() != null) {
            where.and(member.createdAt.goe(HostConditions.startOf(condition.joinedFrom())));
        }
        if (condition.joinedTo() != null) {
            where.and(member.createdAt.lt(HostConditions.startOf(condition.joinedTo().plusDays(1))));
        }
        if (condition.host() != null) {
            BooleanExpression isHost = JPAExpressions.selectOne().from(host)
                    .where(host.memberId.eq(member.id), host.status.in(HostStatus.ACTIVE, HostStatus.SUSPENDED))
                    .exists();
            where.and(condition.host() ? isHost : isHost.not());
        }
        if (condition.status() != null) {
            where.and(member.status.eq(condition.status().toStored()));
        }
        return where;
    }
}
