package com.gachibook.program.search;

import static com.gachibook.program.QProgram.program;

import com.gachibook.program.GuestVisibility;
import com.gachibook.program.search.ProgramRegionList.Region;
import com.gachibook.program.search.ProgramRegionList.Sido;
import com.querydsl.core.Tuple;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** 손님에게 보이는 프로그램이 있는 지역 (007 research R9) */
@Repository
@Transactional(readOnly = true)
public class ProgramRegions {

    private static final int SIDO_CODE_LENGTH = 2;

    private final JPAQueryFactory queries;
    private final Clock clock;

    public ProgramRegions(EntityManager entityManager, Clock clock) {
        this.queries = new JPAQueryFactory(entityManager);
        this.clock = clock;
    }

    /** 코드 순의 시·도와 그 안의 시·군·구 */
    public ProgramRegionList getAll() {
        // 이름이 둘인 코드는 가장 최근에 수정한 프로그램의 이름을 쓰므로 최근 것부터 읽고 처음 것만 남김
        List<Tuple> rows = queries.select(program.place.regionCode, program.place.sido, program.place.sigungu)
                .from(program).where(GuestVisibility.all(clock.instant()))
                .groupBy(program.place.regionCode, program.place.sido, program.place.sigungu)
                .orderBy(program.updatedAt.max().desc(), program.id.max().desc()).fetch();
        Map<String, String> sidoNames = new TreeMap<>();
        Map<String, String> regionNames = new TreeMap<>();
        for (Tuple row : rows) {
            String code = row.get(program.place.regionCode);
            sidoNames.putIfAbsent(sidoOf(code), row.get(program.place.sido));
            if (row.get(program.place.sigungu) != null) {
                regionNames.putIfAbsent(code, row.get(program.place.sigungu));
            }
        }
        List<Sido> items = new ArrayList<>();
        sidoNames.forEach((sido, name) -> items.add(new Sido(sido, name, regionNames.entrySet().stream()
                .filter(region -> sidoOf(region.getKey()).equals(sido))
                .map(region -> new Region(region.getKey(), region.getValue())).toList())));
        return new ProgramRegionList(items);
    }

    private static String sidoOf(String regionCode) {
        return regionCode.substring(0, SIDO_CODE_LENGTH);
    }
}
