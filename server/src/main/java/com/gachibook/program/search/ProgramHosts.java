package com.gachibook.program.search;

import static com.gachibook.host.profile.QHost.host;
import static com.gachibook.program.QProgram.program;

import com.gachibook.common.response.ApiError;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.search.SearchKeyword;
import com.gachibook.program.GuestVisibility;
import com.gachibook.program.search.ProgramHostList.HostName;
import com.querydsl.core.BooleanBuilder;
import com.querydsl.jpa.JPAExpressions;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** 목록에 나올 프로그램이 있는 호스트 (007 FR-001, C-02) */
@Repository
@Transactional(readOnly = true)
public class ProgramHosts {

    private static final int MAX_COUNT = 5;

    private final JPAQueryFactory queries;
    private final Clock clock;

    public ProgramHosts(EntityManager entityManager, Clock clock) {
        this.queries = new JPAQueryFactory(entityManager);
        this.clock = clock;
    }

    /** 활동명으로 찾은 호스트나 그 번호의 호스트. 가나다순으로 5명까지 준다 */
    public ProgramHostList find(String keyword, Long id) {
        List<ApiError.FieldError> errors = new ArrayList<>();
        List<String> words = SearchKeyword.read(keyword, errors).words();
        // 조건 없이 부르면 호스트 전체를 훑을 수 있게 되므로 둘 가운데 하나를 꼭 받음
        if (words.isEmpty() == (id == null)) {
            errors.add(new ApiError.FieldError("keyword", "검색어와 호스트 번호 가운데 하나만 보내 주세요."));
        }
        if (!errors.isEmpty()) {
            throw BusinessException.invalidFields(errors);
        }
        BooleanBuilder where = new BooleanBuilder();
        words.forEach(word -> where.and(host.info.activityName.containsIgnoreCase(word)));
        if (id != null) {
            where.and(host.id.eq(id));
        }
        return new ProgramHostList(queries.select(host.id, host.info.activityName).from(host)
                .where(where, JPAExpressions.selectOne().from(program)
                        .where(program.hostMemberId.eq(host.memberId), GuestVisibility.all(clock.instant())).exists())
                .orderBy(host.info.activityName.asc(), host.id.asc()).limit(MAX_COUNT).fetch().stream()
                .map(row -> new HostName(row.get(host.id), row.get(host.info.activityName))).toList());
    }
}
