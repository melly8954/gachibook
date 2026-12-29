package com.gachibook.program;

import static com.gachibook.booking.core.QBooking.booking;
import static com.gachibook.category.QCategory.category;
import static com.gachibook.image.QStoredImage.storedImage;
import static com.gachibook.program.QProgram.program;
import static com.gachibook.program.schedule.QProgramSchedule.programSchedule;

import com.gachibook.booking.core.BookingPresence;
import com.gachibook.booking.core.BookingStatus;
import com.gachibook.category.Category;
import com.gachibook.category.CategoryRepository;
import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.image.ImageFiles;
import com.gachibook.image.ImageSize;
import com.gachibook.image.StoredImage;
import com.gachibook.image.StoredImageRepository;
import com.gachibook.image.UploadedImage;
import com.gachibook.image.UploadedImages;
import com.gachibook.pricerange.PriceRangeConditions;
import com.gachibook.program.ProgramDetail.GuestView;
import com.gachibook.program.schedule.ProgramScheduleRepository;
import com.querydsl.core.BooleanBuilder;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.OrderSpecifier;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.ComparableExpressionBase;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.jpa.JPAExpressions;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** 호스트의 프로그램 조회 (006 H-03, H-04) */
@Repository
@Transactional(readOnly = true)
public class ProgramQuery {

    private static final String UPDATED_AT = "updatedAt";
    private static final String TITLE = "title";
    private static final String PRICE = "price";
    private static final String PENDING = "pendingBookingCount";
    private static final QProgramImage cover = new QProgramImage("cover");

    /**
     * 목록의 조건. 모두 생략할 수 있다. 한 조건의 값은 하나라도, 다른 조건끼리는 모두 맞아야 나온다
     *
     * @param status 비공개에는 운영자 비공개가 들어가지 않는다
     * @param priceRangeId 고르면 가격을 정하지 않은 프로그램은 나오지 않는다
     */
    public record Condition(List<ProgramType> type, List<ProgramDisplayStatus> status, List<Long> priceRangeId,
            List<ConfirmMode> confirmMode, String title) {

        public Condition {
            type = type == null ? List.of() : type;
            status = status == null ? List.of() : status;
            priceRangeId = priceRangeId == null ? List.of() : priceRangeId;
            confirmMode = confirmMode == null ? List.of() : confirmMode;
        }
    }

    private final JPAQueryFactory queries;
    private final ProgramLock lock;
    private final CategoryRepository categories;
    private final StoredImageRepository images;
    private final UploadedImages views;
    private final ProgramScheduleRepository schedules;
    private final BookingPresence bookings;
    private final ImageFiles files;
    private final Clock clock;

    public ProgramQuery(EntityManager entityManager, ProgramLock lock, CategoryRepository categories,
            StoredImageRepository images, UploadedImages views, ProgramScheduleRepository schedules,
            BookingPresence bookings, ImageFiles files, Clock clock) {
        this.queries = new JPAQueryFactory(entityManager);
        this.lock = lock;
        this.categories = categories;
        this.images = images;
        this.views = views;
        this.schedules = schedules;
        this.bookings = bookings;
        this.files = files;
        this.clock = clock;
    }

    /** 자기 프로그램의 한 쪽 */
    public PageResponse<ProgramSummary> find(long memberId, Condition condition, PageQuery page) {
        Pageable pageable = page.toPageable(Set.of(UPDATED_AT, TITLE, PRICE, PENDING),
                Sort.by(UPDATED_AT).descending());
        Sort.Order order = pageable.getSort().iterator().next();
        BooleanBuilder where = where(memberId, condition);
        var upcoming = JPAExpressions.select(programSchedule.count()).from(programSchedule)
                .where(GuestVisibility.isUpcoming(clock.instant()));
        var pending = JPAExpressions.select(booking.count()).from(booking)
                .join(programSchedule).on(programSchedule.id.eq(booking.scheduleId))
                .where(programSchedule.programId.eq(program.id), booking.status.eq(BookingStatus.REQUESTED));
        List<ProgramSummary> items = queries.select(program, category.hidden, storedImage, upcoming, pending)
                .from(program)
                .leftJoin(category).on(category.id.eq(program.content.categoryId))
                .leftJoin(program.images, cover).on(cover.position.eq(0))
                .leftJoin(storedImage).on(storedImage.id.eq(cover.imageId))
                .where(where)
                .orderBy(orderOf(order, pending), program.id.desc())
                .offset(pageable.getOffset()).limit(pageable.getPageSize())
                .fetch().stream()
                .map(row -> {
                    StoredImage image = row.get(storedImage);
                    return ProgramSummary.of(row.get(program),
                            image == null ? null : files.find(image, ImageSize.SMALL).url(),
                            Boolean.TRUE.equals(row.get(category.hidden)), row.get(upcoming),
                            row.get(pending));
                }).toList();
        Long total = queries.select(program.count()).from(program).where(where).fetchOne();
        return PageResponse.from(new PageImpl<>(items, pageable, total == null ? 0 : total));
    }

    // 006 H-03: 가격을 정하지 않은 프로그램은 방향과 관계없이 맨 뒤에 둠
    private static OrderSpecifier<?> orderOf(Sort.Order order, Expression<Long> pending) {
        ComparableExpressionBase<?> sorted = switch (order.getProperty()) {
            case TITLE -> program.content.title;
            case PRICE -> program.content.price;
            case PENDING -> Expressions.asNumber(pending);
            default -> program.updatedAt;
        };
        return (order.isAscending() ? sorted.asc() : sorted.desc()).nullsLast();
    }

    private static BooleanBuilder where(long memberId, Condition condition) {
        BooleanBuilder where = new BooleanBuilder(program.hostMemberId.eq(memberId)).and(program.deletedAt.isNull());
        if (!condition.type().isEmpty()) {
            where.and(program.content.type.in(condition.type()));
        }
        BooleanBuilder status = new BooleanBuilder();
        condition.status().forEach(one -> status.or(isShownAs(one)));
        where.and(status);
        if (!condition.priceRangeId().isEmpty()) {
            where.and(PriceRangeConditions.isIn(program.content.price, condition.priceRangeId()));
        }
        if (!condition.confirmMode().isEmpty()) {
            where.and(program.content.confirmMode.in(condition.confirmMode()));
        }
        if (condition.title() != null && !condition.title().isBlank()) {
            where.and(program.content.title.containsIgnoreCase(condition.title().strip()));
        }
        return where;
    }

    private static BooleanExpression isShownAs(ProgramDisplayStatus status) {
        return status == ProgramDisplayStatus.OPERATOR_HIDDEN ? program.operatorHiddenReason.isNotNull()
                : program.status.eq(ProgramStatus.valueOf(status.name())).and(program.operatorHiddenReason.isNull());
    }

    /** 자기 프로그램의 상세 */
    public ProgramDetail get(long memberId, long id) {
        return toDetail(lock.findOwned(memberId, id));
    }

    /** 이미 읽은 프로그램의 상세. 볼 수 있는 사람인지는 부르는 쪽이 확인한다 */
    public ProgramDetail toDetail(Program found) {
        Long categoryId = found.getContent().getCategoryId();
        Category used = categoryId == null ? null : categories.findById(categoryId).orElse(null);
        return ProgramDetail.of(found, used, imagesOf(found), guestViewOf(found),
                schedules.existsByProgramId(found.getId()), bookings.hasActiveInProgram(found.getId()));
    }

    private List<UploadedImage> imagesOf(Program found) {
        List<Long> ids = found.getImageIds();
        Map<Long, StoredImage> byId = images.findAllById(ids).stream()
                .collect(Collectors.toMap(StoredImage::getId, Function.identity()));
        return ids.stream().map(byId::get).map(views::toView).toList();
    }

    // 일정을 더해도 풀리지 않는 카테고리 숨김을 먼저 알림 (006 research R6)
    private GuestView guestViewOf(Program found) {
        if (found.getDisplayStatus() != ProgramDisplayStatus.PUBLIC) {
            return null;
        }
        Instant now = clock.instant();
        if (!matches(found, GuestVisibility.exceptSchedule())) {
            return GuestView.CATEGORY_HIDDEN;
        }
        return matches(found, GuestVisibility.all(now)) ? GuestView.VISIBLE : GuestView.NO_UPCOMING_SCHEDULE;
    }

    private boolean matches(Program found, BooleanExpression condition) {
        return queries.selectOne().from(program).where(program.id.eq(found.getId()), condition).fetchFirst() != null;
    }
}
