package com.gachibook.program.search;

import static com.gachibook.program.QProgram.program;
import static com.gachibook.program.schedule.QProgramSchedule.programSchedule;
import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.ProgramApiTestBase;
import com.querydsl.core.types.dsl.DateTimeExpression;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;

/** 예약 마감 시각을 조회식에서 계산할 수 있는지 (007 T007, research R2) */
class CloseTimeExpressionTest extends ProgramApiTestBase {

    private static final Duration SECOND = Duration.ofSeconds(1);

    @Autowired
    EntityManager entityManager;

    @ParameterizedTest
    @ValueSource(ints = {0, 24, 168})
    void 첫_회차에서_마감_시간을_뺀_시각을_비교하고_정렬한다(int closeHours) throws Exception {
        App host = host();
        long id = created(host, with(fullForm(), "bookingCloseHours", closeHours));
        Duration close = Duration.ofHours(closeHours);
        newSchedule(id, close.minus(SECOND));
        newSchedule(id, close);
        long later = newSchedule(id, close.plus(SECOND).plus(SECOND)).getId();
        long open = newSchedule(id, close.plus(SECOND)).getId();
        DateTimeExpression<Instant> closeAt = Expressions.dateTimeTemplate(Instant.class, "({0} - {1} hour)",
                programSchedule.firstStartAt, program.content.bookingCloseHours);

        // 비교할 시각의 형식을 밝히지 않으면 마감된 일정이 걸러지지 않음 (007 research R2)
        DateTimeExpression<Instant> now = Expressions.dateTimeTemplate(Instant.class, "cast({0} as Instant)",
                time.instant());

        List<Long> found = new JPAQueryFactory(entityManager).select(programSchedule.id).from(programSchedule)
                .join(program).on(program.id.eq(programSchedule.programId))
                .where(program.id.eq(id), closeAt.gt(now))
                .orderBy(closeAt.asc()).fetch();

        assertThat(found).containsExactly(open, later);
    }
}
