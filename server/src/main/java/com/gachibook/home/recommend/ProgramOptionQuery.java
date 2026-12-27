package com.gachibook.home.recommend;

import static com.gachibook.host.profile.QHost.host;
import static com.gachibook.program.QProgram.program;

import com.gachibook.common.response.ApiError.FieldError;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.search.SearchKeyword;
import com.gachibook.home.recommend.ProgramOptionList.ProgramOption;
import com.gachibook.program.GuestVisibility;
import com.gachibook.program.ProgramStatus;
import com.querydsl.core.BooleanBuilder;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.CaseBuilder;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** 배너와 추천에 고를 프로그램 찾기 (010 A-16, A-17, research R7) */
@Repository
@Transactional(readOnly = true)
public class ProgramOptionQuery {

    private static final int LIMIT = 20;

    private final JPAQueryFactory queries;

    public ProgramOptionQuery(EntityManager entityManager) {
        this.queries = new JPAQueryFactory(entityManager);
    }

    /**
     * 제목이나 활동명에 맞는 프로그램. 최근 공개순이다
     *
     * @param keyword 없으면 null
     */
    public ProgramOptionList find(String keyword) {
        List<FieldError> errors = new ArrayList<>();
        SearchKeyword words = SearchKeyword.read(keyword, errors);
        if (!errors.isEmpty()) {
            throw BusinessException.invalidFields(errors);
        }
        // ProgramRepository.findFeaturableForShare와 같은 범위
        BooleanBuilder where = new BooleanBuilder(program.status.ne(ProgramStatus.DRAFT))
                .and(program.deletedAt.isNull());
        words.words().forEach(word -> where.and(SearchKeyword.normalized(program.content.title)
                .containsIgnoreCase(word).or(host.info.activityName.containsIgnoreCase(word))));
        BooleanExpression visible =
                new CaseBuilder().when(GuestVisibility.exceptSchedule()).then(true).otherwise(false);
        return new ProgramOptionList(queries
                .select(program.id, program.content.title, host.info.activityName, visible)
                .from(program)
                .leftJoin(host).on(host.memberId.eq(program.hostMemberId))
                .where(where)
                .orderBy(program.firstPublishedAt.desc(), program.id.desc())
                .limit(LIMIT).fetch().stream()
                .map(row -> new ProgramOption(row.get(program.id), row.get(program.content.title),
                        row.get(host.info.activityName), Boolean.TRUE.equals(row.get(visible))))
                .toList());
    }
}
