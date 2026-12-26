package com.gachibook.program;

import static com.gachibook.program.QProgram.program;

import com.querydsl.core.types.dsl.CaseBuilder;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** 카테고리를 쓰는 프로그램 수의 조회 (006 research R10). 삭제 표시된 프로그램은 세지 않는다 */
@Repository
@Transactional(readOnly = true)
public class CategoryUsage {

    /** @param published 그중 공개한 것. 예약 가능한 일정이 없는 것도 센다 */
    public record Count(long programs, long published) {

        public static final Count NONE = new Count(0, 0);
    }

    private final JPAQueryFactory queries;

    public CategoryUsage(EntityManager entityManager) {
        this.queries = new JPAQueryFactory(entityManager);
    }

    /** 카테고리 번호마다의 수. 쓰는 프로그램이 없는 카테고리는 들어 있지 않다 */
    public Map<Long, Count> countAll() {
        var published = new CaseBuilder().when(program.status.eq(ProgramStatus.PUBLIC)).then(1L).otherwise(0L)
                .sumLong();
        return queries.select(program.content.categoryId, program.count(), published).from(program)
                .where(program.content.categoryId.isNotNull(), program.deletedAt.isNull())
                .groupBy(program.content.categoryId).fetch().stream()
                .collect(Collectors.toMap(row -> row.get(program.content.categoryId),
                        row -> new Count(row.get(program.count()), row.get(published))));
    }

    /** 쓰는 프로그램이 하나라도 있는지 여부 */
    public boolean isUsed(long categoryId) {
        return queries.selectOne().from(program)
                .where(program.content.categoryId.eq(categoryId), program.deletedAt.isNull()).fetchFirst() != null;
    }
}
