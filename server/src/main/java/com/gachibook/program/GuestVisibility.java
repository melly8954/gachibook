package com.gachibook.program;

import static com.gachibook.category.QCategory.category;
import static com.gachibook.program.QProgram.program;
import static com.gachibook.program.schedule.QProgramSchedule.programSchedule;

import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.JPAExpressions;
import java.time.Instant;

/**
 * 프로그램이 손님에게 보이는 조건 (006 FR-005, research R6). {@code QProgram.program}의 조회에 붙인다
 *
 * <p>목록·검색·추천에는 전체를, 상세에는 일정 조건을 뺀 부분을 쓴다.
 */
public final class GuestVisibility {

    private GuestVisibility() {
    }

    /** 일정 조건을 뺀 부분. 예약 가능한 일정이 없어도 상세는 보인다 */
    public static BooleanExpression exceptSchedule() {
        // 003 FR-001: 숨긴 카테고리의 프로그램은 손님에게 보이지 않음
        return program.status.eq(ProgramStatus.PUBLIC).and(program.deletedAt.isNull())
                .and(program.operatorHiddenReason.isNull())
                .and(JPAExpressions.selectOne().from(category)
                        .where(category.id.eq(program.content.categoryId), category.hidden.isFalse()).exists());
    }

    /** 전체 조건. 예약 가능한 일정이 하나 이상 있어야 한다 */
    public static BooleanExpression all(Instant now) {
        return exceptSchedule()
                .and(JPAExpressions.selectOne().from(programSchedule).where(isUpcoming(now)).exists());
    }

    /** {@code QProgramSchedule.programSchedule}이 그 프로그램의 예약 가능한 일정인지. 마감이 지났거나 정원이 찬 것도 포함한다 */
    public static BooleanExpression isUpcoming(Instant now) {
        return programSchedule.programId.eq(program.id).and(programSchedule.cancelledAt.isNull())
                .and(programSchedule.firstStartAt.gt(now));
    }
}
