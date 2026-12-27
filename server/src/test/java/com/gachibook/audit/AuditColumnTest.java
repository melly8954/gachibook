package com.gachibook.audit;

import static com.gachibook.audit.access.QAccessLog.accessLog;
import static com.gachibook.audit.action.QAuditLog.auditLog;
import static com.gachibook.member.account.QMember.member;
import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.audit.access.AccessCondition;
import com.gachibook.audit.access.AccessKind;
import com.gachibook.audit.access.AccessLog;
import com.gachibook.audit.action.AuditAction;
import com.gachibook.audit.action.AuditChange;
import com.gachibook.audit.action.AuditLog;
import com.gachibook.audit.action.AuditTarget;
import com.gachibook.audit.check.AuditCheck;
import com.gachibook.audit.purge.PurgeLog;
import com.gachibook.common.persistence.RecordEntity;
import com.gachibook.common.security.Role;
import com.gachibook.operator.account.OperatorAccount;
import com.gachibook.support.HostApiTestBase;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.jpa.JPAExpressions;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

/** 선례가 없는 배열과 jsonb 열을 저장하고 찾을 수 있는지 (012 research R13) */
class AuditColumnTest extends HostApiTestBase {

    @Autowired
    EntityManager entityManager;

    @Autowired
    TransactionTemplate transaction;

    @Test
    void 작업_기록의_전후_값을_저장하고_읽는다() {
        List<AuditChange> changes = List.of(new AuditChange("상태", "활동 중", "활동 정지"),
                new AuditChange("비공개된 프로그램", null, "\"따옴표\"와\n줄바꿈"));

        long id = save(new AuditLog(operator(), AuditAction.HOST_SUSPENDED, AuditTarget.host(7), "사유", changes,
                "127.0.0.1"));
        long unchanged = save(new AuditLog(operator(), AuditAction.CATEGORY_UPDATED, AuditTarget.of(3, "공예"), null,
                List.of(), "127.0.0.1"));

        assertThat(find(AuditLog.class, id).getChanges()).isEqualTo(changes);
        assertThat(find(AuditLog.class, unchanged).getChanges()).isEmpty();
        assertThat(queries().select(auditLog.id).from(auditLog)
                .where(auditLog.id.in(id, unchanged), Expressions.booleanTemplate("{0} is null", auditLog.changes))
                .fetch()).isEmpty();
    }

    @Test
    void 본_회원의_배열을_저장하고_번호와_이름으로_찾는다() {
        long first = rename(newMember("a@example.com").getId(), "이하나");
        long second = rename(newMember("b@example.com").getId(), "박두리");
        long host = newMember("h@example.com").getId();
        List<AccessCondition> conditions = List.of(new AccessCondition("예약 번호·이름·연락처", "이***"));

        long both = save(AccessLog.byHost(host, AccessKind.LIST, "H-07", List.of(first, second), conditions, "::1"));
        long one = save(AccessLog.byHost(host, AccessKind.DETAIL, "H-08", List.of(second), List.of(), "::1"));
        long none = save(AccessLog.byHost(host, AccessKind.SEARCH, "H-07", List.of(), conditions, "::1"));

        assertThat(find(AccessLog.class, both).getSubjectMemberIds()).containsExactly(first, second);
        assertThat(find(AccessLog.class, both).getConditions()).isEqualTo(conditions);
        assertThat(find(AccessLog.class, none).getSubjectMemberIds()).isEmpty();
        assertThat(search(host, hasSubject(Expressions.constant(first)))).containsExactly(both);
        assertThat(search(host, hasSubject(Expressions.constant(second)))).containsExactly(both, one);
        assertThat(search(host, JPAExpressions.selectOne().from(member)
                .where(member.name.contains("하나"), hasSubject(member.id)).exists())).containsExactly(both);
    }

    @Test
    void 파기_기록과_점검_표시를_저장하고_읽는다() {
        long purged = save(new PurgeLog(7, List.of("이름", "이메일"), "회원 탈퇴", "시스템"));
        // 다른 테스트가 쓰지 않는 달
        long checked = save(new AuditCheck(YearMonth.of(1990, 5), operator(), null));

        assertThat(find(PurgeLog.class, purged).getItems()).containsExactly("이름", "이메일");
        assertThat(find(AuditCheck.class, checked).getMonth()).isEqualTo(YearMonth.of(1990, 5));
    }

    private static BooleanExpression hasSubject(Expression<Long> memberId) {
        return Expressions.booleanTemplate("array_contains({0}, {1})", accessLog.subjectMemberIds, memberId);
    }

    private List<Long> search(long host, BooleanExpression condition) {
        return queries().select(accessLog.id).from(accessLog).where(accessLog.hostMemberId.eq(host), condition)
                .orderBy(accessLog.id.asc()).fetch();
    }

    private long rename(long id, String name) {
        jdbc.sql("update member set name = ? where id = ?").param(name).param(id).update();
        return id;
    }

    private OperatorAccount operator() {
        return operators.findById(staff(Role.OPERATIONS).id()).orElseThrow();
    }

    private long save(RecordEntity record) {
        transaction.executeWithoutResult(tx -> entityManager.persist(record));
        return record.getId();
    }

    private <T> T find(Class<T> type, long id) {
        return entityManager.find(type, id);
    }

    private JPAQueryFactory queries() {
        return new JPAQueryFactory(entityManager);
    }
}
