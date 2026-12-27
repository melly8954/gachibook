package com.gachibook.home.recommend;

import static com.gachibook.home.recommend.QRecommendedProgram.recommendedProgram;
import static com.gachibook.host.profile.QHost.host;
import static com.gachibook.program.QProgram.program;

import com.gachibook.category.QCategory;
import com.gachibook.home.ExposurePeriod;
import com.gachibook.home.recommend.RecommendationList.Recommendation;
import com.gachibook.home.recommend.RecommendationList.RecommendationProgram;
import com.gachibook.program.GuestVisibility;
import com.gachibook.program.ProgramStatus;
import com.querydsl.core.Tuple;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.CaseBuilder;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** 추천 프로그램 조회 (010 C-01, A-17, research R7) */
@Repository
@Transactional(readOnly = true)
public class RecommendationQuery {

    // 010 FR-002: 홈에 보이는 최대 개수
    private static final int HOME_LIMIT = 6;

    // GuestVisibility가 쓰는 이름과 겹치지 않게 함
    private static final QCategory usedCategory = new QCategory("usedCategory");

    private final JPAQueryFactory queries;
    private final Clock clock;

    public RecommendationQuery(EntityManager entityManager, Clock clock) {
        this.queries = new JPAQueryFactory(entityManager);
        this.clock = clock;
    }

    /** 홈에 보일 프로그램의 번호. 보이는 순서다 */
    public List<Long> findLiveProgramIds(Instant now) {
        return queries.select(program.id).from(recommendedProgram)
                .join(program).on(program.id.eq(recommendedProgram.programId))
                .where(recommendedProgram.startsAt.loe(now), recommendedProgram.endsAt.gt(now),
                        GuestVisibility.all(now))
                .orderBy(recommendedProgram.displayOrder.asc(), recommendedProgram.id.asc())
                .limit(HOME_LIMIT).fetch();
    }

    /** 전체 줄. 보이지 않는 줄은 이유를 함께 준다 */
    public RecommendationList findAll() {
        Instant now = clock.instant();
        BooleanExpression visible =
                new CaseBuilder().when(GuestVisibility.all(now)).then(true).otherwise(false);
        // 호스트와 카테고리가 지워진 줄도 빠지지 않게 외부 조인
        List<Tuple> rows = queries.select(recommendedProgram, program.id, program.content.title, program.status,
                        program.operatorHiddenReason, program.deletedAt, usedCategory.hidden,
                        host.info.activityName, visible)
                .from(recommendedProgram)
                .join(program).on(program.id.eq(recommendedProgram.programId))
                .leftJoin(usedCategory).on(usedCategory.id.eq(program.content.categoryId))
                .leftJoin(host).on(host.memberId.eq(program.hostMemberId))
                .orderBy(recommendedProgram.displayOrder.asc(), recommendedProgram.id.asc())
                .fetch();
        List<Recommendation> items = new ArrayList<>();
        int live = 0;
        for (Tuple row : rows) {
            RecommendedProgram found = row.get(recommendedProgram);
            ExposurePeriod period = found.getPeriod();
            RecommendationStatus status = hiddenReason(row, period, Boolean.TRUE.equals(row.get(visible)), now);
            if (status == null) {
                status = live < HOME_LIMIT ? RecommendationStatus.LIVE : RecommendationStatus.OVER_LIMIT;
                live++;
            }
            items.add(new Recommendation(found.getId(),
                    new RecommendationProgram(row.get(program.id), row.get(program.content.title),
                            row.get(host.info.activityName)),
                    period.startsAt(), period.endsAt(), status, found.getVersion()));
        }
        return new RecommendationList(items);
    }

    /** 홈에 보일 수 없는 이유. 보일 수 있으면 null */
    private static RecommendationStatus hiddenReason(Tuple row, ExposurePeriod period, boolean visible,
            Instant now) {
        if (row.get(program.deletedAt) != null) {
            return RecommendationStatus.DELETED;
        }
        if (row.get(program.operatorHiddenReason) != null) {
            return RecommendationStatus.OPERATOR_HIDDEN;
        }
        if (row.get(program.status) != ProgramStatus.PUBLIC) {
            return RecommendationStatus.PRIVATE;
        }
        if (Boolean.TRUE.equals(row.get(usedCategory.hidden))) {
            return RecommendationStatus.CATEGORY_HIDDEN;
        }
        if (period.isEnded(now)) {
            return RecommendationStatus.ENDED;
        }
        if (period.isUpcoming(now)) {
            return RecommendationStatus.UPCOMING;
        }
        // 보이는 조건 가운데 앞에서 보지 않은 것은 일정뿐임
        return visible ? null : RecommendationStatus.NO_SCHEDULE;
    }
}
