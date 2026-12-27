package com.gachibook.notice;

import static com.gachibook.notice.QNotice.notice;

import com.gachibook.common.paging.CursorResponse;
import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.common.response.ApiError;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.common.search.SearchKeyword;
import com.querydsl.core.BooleanBuilder;
import com.querydsl.core.types.OrderSpecifier;
import com.querydsl.core.types.Predicate;
import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** 공지 조회 (010 C-12, C-13, H-10, A-18, A-19) */
@Repository
@Transactional(readOnly = true)
public class NoticeQuery {

    private static final int PAGE_SIZE = 10;
    private static final String PUBLISH_AT = "publishAt";

    // 010 research R4: 고정한 것 먼저, 게시 시각 최신순
    private static final OrderSpecifier<?>[] READING_ORDER =
            {notice.pinned.desc(), notice.publishAt.desc(), notice.id.desc()};

    /** 관리 목록의 조건. 모두 생략할 수 있다 */
    public record Condition(NoticeAudience audience, NoticeDisplayStatus status, Boolean operational,
            String keyword) {
    }

    private final JPAQueryFactory queries;
    private final NoticeRepository notices;
    private final NoticeImages images;
    private final Clock clock;

    public NoticeQuery(EntityManager entityManager, NoticeRepository notices, NoticeImages images, Clock clock) {
        this.queries = new JPAQueryFactory(entityManager);
        this.notices = notices;
        this.images = images;
        this.clock = clock;
    }

    /**
     * 손님 목록의 한 쪽. 전체 수는 첫 쪽에만 담는다
     *
     * @param encodedCursor 첫 쪽이면 null
     */
    public CursorResponse<PublicNoticeItem> findForGuest(String keyword, String encodedCursor) {
        BooleanBuilder where = titleContains(keyword).and(isVisibleToGuest(clock.instant()));
        NoticeCursor cursor = encodedCursor == null ? null : NoticeCursor.decode(encodedCursor);
        List<PublicNoticeItem> rows = queries.select(Projections.constructor(PublicNoticeItem.class, notice.id,
                        notice.title, notice.pinned, notice.publishAt))
                .from(notice).where(where, cursor == null ? null : after(cursor)).orderBy(READING_ORDER)
                // 하나 더 읽어 다음 쪽이 있는지 확인
                .limit(PAGE_SIZE + 1L).fetch();
        List<PublicNoticeItem> items = rows.subList(0, Math.min(PAGE_SIZE, rows.size()));
        String next = null;
        if (rows.size() > PAGE_SIZE) {
            PublicNoticeItem last = items.getLast();
            next = new NoticeCursor(last.pinned(), last.publishedAt(), last.id()).encode();
        }
        return cursor == null ? CursorResponse.first(items, next, count(where)) : CursorResponse.next(items, next);
    }

    /** 손님이 보는 공지. 볼 수 없는 이유는 구분해 알리지 않는다 */
    public PublicNotice getForGuest(long id) {
        Notice found = getVisible(id, isVisibleToGuest(clock.instant()));
        return new PublicNotice(found.getId(), found.getTitle(), found.isPinned(), found.getPublishAt(),
                found.getBody(), images.find(found.getImageIds()));
    }

    /** 호스트 센터 목록의 한 쪽. 정렬은 하나다 */
    public PageResponse<HostNoticeItem> findForHost(String keyword, PageQuery page) {
        Pageable pageable = page.toPageable(Set.of(), Sort.unsorted());
        BooleanBuilder where = titleContains(keyword).and(isPublished(clock.instant()));
        List<HostNoticeItem> items = queries.select(Projections.constructor(HostNoticeItem.class, notice.id,
                        notice.title, notice.pinned, notice.publishAt, notice.audience))
                .from(notice).where(where).orderBy(READING_ORDER)
                .offset(pageable.getOffset()).limit(pageable.getPageSize()).fetch();
        return PageResponse.from(new PageImpl<>(items, pageable, count(where)));
    }

    /** 호스트 센터에서 펼친 공지 */
    public HostNotice getForHost(long id) {
        Notice found = getVisible(id, isPublished(clock.instant()));
        return new HostNotice(found.getId(), found.getTitle(), found.isPinned(), found.getPublishAt(),
                found.getBody(), images.find(found.getImageIds()), found.getAudience());
    }

    /** 관리 목록의 한 쪽. 게시 시각이 없는 작성 중 공지는 정렬과 관계없이 맨 앞이다 */
    public PageResponse<AdminNoticeSummary> findForAdmin(Condition condition, PageQuery page) {
        Pageable pageable = page.toPageable(Set.of(PUBLISH_AT), Sort.by(PUBLISH_AT).descending());
        boolean ascending = pageable.getSort().getOrderFor(PUBLISH_AT).isAscending();
        Instant now = clock.instant();
        BooleanBuilder where = titleContains(condition.keyword());
        if (condition.audience() != null) {
            where.and(notice.audience.eq(condition.audience()));
        }
        if (condition.status() != null) {
            where.and(hasStatus(condition.status(), now));
        }
        if (condition.operational() != null) {
            where.and(notice.operational.eq(condition.operational()));
        }
        List<AdminNoticeSummary> items = queries.select(notice.id, notice.title, notice.audience, notice.pinned,
                        notice.operational, notice.status, notice.publishAt, notice.notifyDue, notice.notifiedAt,
                        notice.version)
                .from(notice).where(where)
                .orderBy((ascending ? notice.publishAt.asc() : notice.publishAt.desc()).nullsFirst(),
                        notice.id.desc())
                .offset(pageable.getOffset()).limit(pageable.getPageSize()).fetch().stream()
                .map(row -> new AdminNoticeSummary(row.get(notice.id), row.get(notice.title),
                        row.get(notice.audience), row.get(notice.pinned), row.get(notice.operational),
                        NoticeDisplayStatus.of(row.get(notice.status), row.get(notice.publishAt), now),
                        row.get(notice.publishAt), row.get(notice.notifyDue),
                        row.get(notice.notifiedAt), row.get(notice.version)))
                .toList();
        return PageResponse.from(new PageImpl<>(items, pageable, count(where)));
    }

    /** 관리자가 보는 공지 */
    public AdminNotice getForAdmin(long id) {
        Notice found = notices.findById(id).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        return AdminNotice.of(found, images.find(found.getImageIds()), clock.instant());
    }

    // 010 research R3: 게시 시각에 상태를 바꾸는 작업이 없으므로 조회할 때의 시각으로 정함
    private static BooleanExpression isPublished(Instant now) {
        return hasStatus(NoticeDisplayStatus.PUBLISHED, now);
    }

    /** 손님에게 보이는 조건. {@code QNotice.notice}의 조회에 붙인다 */
    public static BooleanExpression isVisibleToGuest(Instant now) {
        return isPublished(now).and(notice.audience.eq(NoticeAudience.ALL));
    }

    /** {@link NoticeDisplayStatus#of}와 같은 규칙 */
    private static BooleanExpression hasStatus(NoticeDisplayStatus status, Instant now) {
        return switch (status) {
            case DRAFT -> notice.status.eq(NoticeStatus.DRAFT);
            case SCHEDULED -> notice.status.eq(NoticeStatus.PUBLISHED).and(notice.publishAt.gt(now));
            case PUBLISHED -> notice.status.eq(NoticeStatus.PUBLISHED).and(notice.publishAt.loe(now));
            case HIDDEN -> notice.status.eq(NoticeStatus.HIDDEN);
        };
    }

    private static BooleanBuilder titleContains(String keyword) {
        List<ApiError.FieldError> errors = new ArrayList<>();
        SearchKeyword words = SearchKeyword.read(keyword, errors);
        if (!errors.isEmpty()) {
            throw BusinessException.invalidFields(errors);
        }
        BooleanBuilder where = new BooleanBuilder();
        words.words().forEach(word -> where.and(notice.title.containsIgnoreCase(word)));
        return where;
    }

    private static BooleanExpression after(NoticeCursor cursor) {
        BooleanExpression later = notice.publishAt.lt(cursor.publishAt())
                .or(notice.publishAt.eq(cursor.publishAt()).and(notice.id.lt(cursor.id())));
        return cursor.pinned() ? notice.pinned.isFalse().or(later) : notice.pinned.isFalse().and(later);
    }

    private Notice getVisible(long id, BooleanExpression visible) {
        Notice found = queries.selectFrom(notice).where(notice.id.eq(id), visible).fetchOne();
        if (found == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        return found;
    }

    private long count(Predicate where) {
        Long total = queries.select(notice.count()).from(notice).where(where).fetchOne();
        return total == null ? 0 : total;
    }
}
