package com.gachibook.program;

import static com.gachibook.program.QProgram.program;
import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.ProgramApiTestBase;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** 손님에게 보이는 조건 (006 FR-005, research R6) */
class GuestVisibilityTest extends ProgramApiTestBase {

    private static final Duration DAY = Duration.ofDays(1);

    @Autowired
    EntityManager entityManager;

    @Test
    void 조건을_하나씩_어긴_프로그램은_보이지_않는다() throws Exception {
        App host = host();
        long complete = visible(host);
        // 마감(24시간 전)은 지났고 시작은 안 한 일정
        long closed = published(host, fullForm());
        newSchedule(closed, Duration.ofHours(1), DAY);

        long noSchedule = published(host, fullForm());
        long cancelled = published(host, fullForm());
        cancelSchedule(newSchedule(cancelled, DAY));
        // 과정형의 첫 회차만 시작함
        long started = published(host, fullForm());
        newSchedule(started, Duration.ofHours(-1), DAY);
        // 시작 시각이 되면 시작한 것
        long startingNow = published(host, fullForm());
        newSchedule(startingNow, Duration.ZERO, DAY);

        long draft = created(host, fullForm());
        newSchedule(draft, DAY);
        expectOk(unpublish(host, visible(host)));
        hideByOperator(visible(host), "사유");
        long deleted = visible(host);
        expectOk(unpublish(host, deleted));
        expectOk(delete(host, deleted));
        Map<String, Object> hiddenForm = fullForm();
        newSchedule(published(host, hiddenForm), DAY);
        hideCategory((long) hiddenForm.get("categoryId"));

        assertThat(find(GuestVisibility.all(time.instant()))).containsExactly(complete, closed);
        assertThat(find(GuestVisibility.exceptSchedule()))
                .containsExactly(complete, closed, noSchedule, cancelled, started, startingNow);
    }

    private long visible(App host) throws Exception {
        long id = published(host, fullForm());
        newSchedule(id, DAY, DAY.multipliedBy(2));
        return id;
    }

    private List<Long> find(BooleanExpression condition) {
        return new JPAQueryFactory(entityManager).select(program.id).from(program).where(condition)
                .orderBy(program.id.asc()).fetch();
    }
}
