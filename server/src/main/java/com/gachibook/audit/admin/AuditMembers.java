package com.gachibook.audit.admin;

import static com.gachibook.host.profile.QHost.host;
import static com.gachibook.member.account.QMember.member;

import com.gachibook.host.profile.HostConditions;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.Predicate;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.JPAExpressions;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 기록에 번호로만 적힌 회원의 이름을 볼 때 읽는 도구. 삭제 예정 시각이 지난 회원은 번호뿐이다 (012 FR-009) */
final class AuditMembers {

    // 이보다 길면 회원 번호가 될 수 없음
    private static final int MAX_ID_DIGITS = 18;

    private final Map<Long, AuditMember> named;

    private AuditMembers(Map<Long, AuditMember> named) {
        this.named = named;
    }

    static AuditMembers read(JPAQueryFactory queries, Collection<Long> ids, Instant now) {
        return new AuditMembers(queries.select(member.id, member.name, host.info.activityName).from(member)
                .leftJoin(host).on(host.memberId.eq(member.id))
                .where(member.id.in(ids), HostConditions.memberExists(now)).fetch().stream()
                .map(row -> new AuditMember(row.get(member.id), row.get(member.name),
                        row.get(host.info.activityName)))
                .collect(Collectors.toMap(AuditMember::memberId, Function.identity())));
    }

    AuditMember of(long id) {
        return named.getOrDefault(id, new AuditMember(id, null, null));
    }

    /** 숫자뿐이라 회원 번호로 찾는 말인지 여부. 아니면 이름으로 찾는 것이다 */
    static boolean isNumber(String search) {
        return search.strip().matches("[0-9]+");
    }

    /** 숫자로 찾을 때의 회원 번호. 번호가 될 수 없으면 null */
    static Long idOf(String number) {
        String stripped = number.strip();
        return stripped.length() > MAX_ID_DIGITS ? null : Long.valueOf(stripped);
    }

    /** 이름이나 활동명에 찾는 말이 든 회원이 있음 */
    static BooleanExpression existsNamed(String search, Function<Expression<Long>, Predicate> related, Instant now) {
        return JPAExpressions.selectOne().from(member).leftJoin(host).on(host.memberId.eq(member.id))
                .where(related.apply(member.id), HostConditions.memberExists(now),
                        member.name.contains(search.strip())
                                .or(HostConditions.nameContains(host.info.activityName, search))).exists();
    }
}
