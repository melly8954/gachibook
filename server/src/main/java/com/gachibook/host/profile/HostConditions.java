package com.gachibook.host.profile;

import static com.gachibook.member.account.QMember.member;

import com.gachibook.common.time.ClockConfig;
import com.gachibook.member.account.MemberStatus;
import com.gachibook.member.account.QMember;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.StringPath;
import java.time.Instant;
import java.time.LocalDate;

/** 심사 목록과 호스트 목록이 함께 쓰는 조회 조건 (005 research R11) */
public final class HostConditions {

    private HostConditions() {
    }

    /** 있는 회원. 삭제 예정 시각이 지났으면 예약 작업이 지우기 전이어도 없는 것으로 본다 (004 research R8) */
    public static BooleanExpression memberExists(Instant now) {
        return memberExists(member, now);
    }

    /** 한 조회에 회원이 둘 나올 때의 {@link #memberExists(Instant)} */
    public static BooleanExpression memberExists(QMember of, Instant now) {
        return of.status.eq(MemberStatus.ACTIVE).or(of.deletionScheduledAt.gt(now));
    }

    /** 활동명에 찾는 말이 들어 있음. 두 쪽 모두 비교용 값으로 바꿔 본다 */
    // 활동명 열은 정렬 때문에 "C" 규칙을 쓰는데, 이 규칙의 lower는 영문만 바꿔 서버의 비교용 값과 달라짐
    public static BooleanExpression nameContains(StringPath name, String search) {
        return Expressions.stringTemplate("lower(collate(replace({0}, ' ', '') as pg_unicode_fast))", name)
                .contains(ActivityName.keyOf(search));
    }

    /** 한국 시각으로 그날이 시작하는 때 */
    public static Instant startOf(LocalDate date) {
        return date.atStartOfDay(ClockConfig.KST).toInstant();
    }
}
