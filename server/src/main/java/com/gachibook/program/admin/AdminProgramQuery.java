package com.gachibook.program.admin;

import static com.gachibook.host.profile.QHost.host;
import static com.gachibook.image.QStoredImage.storedImage;
import static com.gachibook.member.account.QMember.member;
import static com.gachibook.program.QProgram.program;

import com.gachibook.category.CategoryRepository;
import com.gachibook.category.QCategory;
import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.host.profile.HostConditions;
import com.gachibook.image.ImageFiles;
import com.gachibook.image.ImageSize;
import com.gachibook.image.StoredImage;
import com.gachibook.program.GuestVisibility;
import com.gachibook.program.Program;
import com.gachibook.program.ProgramDetail.GuestView;
import com.gachibook.program.ProgramDetail.ProgramCategory;
import com.gachibook.program.ProgramDisplayStatus;
import com.gachibook.program.ProgramQuery;
import com.gachibook.program.ProgramStatus;
import com.gachibook.program.QProgramImage;
import com.querydsl.core.BooleanBuilder;
import com.querydsl.core.Tuple;
import com.querydsl.core.types.dsl.CaseBuilder;
import com.querydsl.core.types.dsl.NumberExpression;
import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** 운영자의 프로그램 조회 (011 FR-001, A-10, A-11, research R4, R10) */
@Repository
@Transactional(readOnly = true)
public class AdminProgramQuery {

    private static final String CREATED_AT = "createdAt";
    // GuestVisibility의 하위 조회가 같은 이름의 category를 쓰므로 다른 별칭을 씀
    private static final QCategory used = new QCategory("used");
    private static final QProgramImage cover = new QProgramImage("cover");
    private static final int VISIBLE = 2;
    private static final int NO_UPCOMING_SCHEDULE = 1;
    private static final int NOT_SHOWN = 0;

    /** 목록의 탭 */
    public enum Tab {
        OPERATING, DELETED
    }

    /** 목록의 조건. 모두 생략할 수 있다. 날짜는 한국 시각이고 양 끝을 포함한다. 비공개에는 운영자 비공개가 들어가지 않는다 */
    public record Condition(Tab tab, String activityName, ProgramDisplayStatus status, Long categoryId, String title,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate createdFrom,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate createdTo) {
    }

    private final JPAQueryFactory queries;
    private final ProgramQuery details;
    private final CategoryRepository categories;
    private final ImageFiles files;
    private final Clock clock;

    public AdminProgramQuery(EntityManager entityManager, ProgramQuery details, CategoryRepository categories,
            ImageFiles files, Clock clock) {
        this.queries = new JPAQueryFactory(entityManager);
        this.details = details;
        this.categories = categories;
        this.files = files;
        this.clock = clock;
    }

    /** 모든 호스트의 프로그램 한 쪽 */
    public PageResponse<AdminProgramItem> find(Condition condition, PageQuery page) {
        Pageable pageable = page.toPageable(Set.of(CREATED_AT), Sort.by(CREATED_AT).descending());
        boolean ascending = pageable.getSort().getOrderFor(CREATED_AT).isAscending();
        BooleanBuilder where = where(condition);
        Instant now = clock.instant();
        // 행마다 따로 조회하지 않게 한 조회에 담음
        NumberExpression<Integer> visibility = new CaseBuilder().when(GuestVisibility.all(now)).then(VISIBLE)
                .when(GuestVisibility.exceptSchedule()).then(NO_UPCOMING_SCHEDULE).otherwise(NOT_SHOWN);

        List<AdminProgramItem> items = withHost(
                queries.select(program, host.info.activityName, used.name, used.hidden, storedImage, visibility), now)
                .leftJoin(used).on(used.id.eq(program.content.categoryId))
                .leftJoin(program.images, cover).on(cover.position.eq(0))
                .leftJoin(storedImage).on(storedImage.id.eq(cover.imageId))
                .where(where)
                .orderBy(ascending ? program.createdAt.asc() : program.createdAt.desc(), program.id.asc())
                .offset(pageable.getOffset()).limit(pageable.getPageSize())
                .fetch().stream()
                .map(row -> {
                    Program found = row.get(program);
                    return AdminProgramItem.of(found, coverUrlOf(row.get(storedImage)),
                            row.get(host.info.activityName), row.get(used.name),
                            Boolean.TRUE.equals(row.get(used.hidden)), guestViewOf(found, row.get(visibility)));
                }).toList();
        Long total = withHost(queries.select(program.count()), now).where(where).fetchOne();
        return PageResponse.from(new PageImpl<>(items, pageable, total == null ? 0 : total));
    }

    /** 프로그램 상세. 작성 중인 것과 삭제 표시된 것도 보인다 */
    public AdminProgramDetail get(long id) {
        Tuple row = withHost(queries.select(program, host.info.activityName), clock.instant())
                .where(program.id.eq(id)).fetchOne();
        if (row == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        Program found = row.get(program);
        return AdminProgramDetail.of(found, details.toDetail(found), row.get(host.info.activityName));
    }

    /** 조건에서 고를 카테고리 */
    public AdminProgramFilterOptions getFilterOptions() {
        return new AdminProgramFilterOptions(categories.findAllByOrderByDisplayOrderAscIdAsc().stream()
                .map(one -> new ProgramCategory(one.getId(), one.getName(), one.isHidden())).toList());
    }

    // 011 research R5: 탈퇴한 회원의 활동명은 지워지기 전이어도 보이거나 찾아지지 않음
    private static <T> JPAQuery<T> withHost(JPAQuery<T> query, Instant now) {
        return query.from(program)
                .leftJoin(member).on(member.id.eq(program.hostMemberId).and(HostConditions.memberExists(now)))
                .leftJoin(host).on(host.memberId.eq(member.id));
    }

    private String coverUrlOf(StoredImage image) {
        return image == null ? null : files.find(image, ImageSize.SMALL).url();
    }

    private static GuestView guestViewOf(Program found, int visibility) {
        if (found.getDisplayStatus() != ProgramDisplayStatus.PUBLIC) {
            return null;
        }
        return switch (visibility) {
            case VISIBLE -> GuestView.VISIBLE;
            case NO_UPCOMING_SCHEDULE -> GuestView.NO_UPCOMING_SCHEDULE;
            default -> GuestView.CATEGORY_HIDDEN;
        };
    }

    private static BooleanBuilder where(Condition condition) {
        BooleanBuilder where = new BooleanBuilder(condition.tab() == Tab.DELETED ? program.deletedAt.isNotNull()
                : program.deletedAt.isNull());
        if (condition.activityName() != null && !condition.activityName().isBlank()) {
            where.and(HostConditions.nameContains(host.info.activityName, condition.activityName()));
        }
        if (condition.status() == ProgramDisplayStatus.OPERATOR_HIDDEN) {
            where.and(program.operatorHiddenReason.isNotNull());
        } else if (condition.status() != null) {
            where.and(program.status.eq(ProgramStatus.valueOf(condition.status().name())))
                    .and(program.operatorHiddenReason.isNull());
        }
        if (condition.categoryId() != null) {
            where.and(program.content.categoryId.eq(condition.categoryId()));
        }
        if (condition.title() != null && !condition.title().isBlank()) {
            where.and(program.content.title.containsIgnoreCase(condition.title().strip()));
        }
        if (condition.createdFrom() != null) {
            where.and(program.createdAt.goe(HostConditions.startOf(condition.createdFrom())));
        }
        if (condition.createdTo() != null) {
            where.and(program.createdAt.lt(HostConditions.startOf(condition.createdTo().plusDays(1))));
        }
        return where;
    }
}
