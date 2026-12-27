package com.gachibook.program.search;

import com.gachibook.common.paging.CursorResponse;
import com.gachibook.program.search.ProgramSearchQuery.Found;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 손님의 프로그램 목록 조회 (007 FR-001, C-02) */
@Service
@Transactional(readOnly = true)
public class ProgramSearchService {

    private final ProgramSearchQuery query;
    private final ProgramCardService cards;
    private final Clock clock;

    ProgramSearchService(ProgramSearchQuery query, ProgramCardService cards, Clock clock) {
        this.query = query;
        this.cards = cards;
        this.clock = clock;
    }

    /** 조건에 맞는 프로그램의 한 쪽. 전체 수는 첫 쪽에만 담는다 */
    public CursorResponse<ProgramCard> search(ProgramSearchRequest request) {
        ProgramSearchCondition condition = ProgramSearchCondition.from(request);
        // 고르는 조회와 카드를 만드는 조회가 같은 시각을 써야 순서와 표시가 어긋나지 않음
        Instant now = clock.instant();
        Found found = query.find(condition, now);
        List<ProgramCard> items = cards.getCards(found.ids(), condition.period(), now);
        return condition.cursor() == null
                ? CursorResponse.first(items, found.nextCursor(), query.count(condition, now))
                : CursorResponse.next(items, found.nextCursor());
    }

    /**
     * 예약할 수 있는 프로그램 가운데 일정이 가까운 것. 같은 조건으로 찾은 목록의 앞부분과 같다 (010 research R8)
     *
     * @param count 목록 한 쪽의 크기까지
     */
    public List<ProgramCard> findNearestBookable(int count, Instant now) {
        ProgramSearchCondition condition = ProgramSearchCondition.nearestBookable();
        List<Long> ids = query.find(condition, now).ids();
        return cards.getCards(ids.subList(0, Math.min(count, ids.size())), condition.period(), now);
    }
}
