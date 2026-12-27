package com.gachibook.home.banner;

import static com.gachibook.home.banner.QBanner.banner;
import static com.gachibook.image.QStoredImage.storedImage;
import static com.gachibook.notice.QNotice.notice;
import static com.gachibook.program.QProgram.program;

import com.gachibook.category.QCategory;
import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.common.response.ApiError;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.home.ExposurePeriod;
import com.gachibook.home.banner.AdminBanner.AdminBannerLink;
import com.gachibook.home.banner.PublicBanner.PublicBannerLink;
import com.gachibook.image.ImageFiles;
import com.gachibook.image.ImageSize;
import com.gachibook.image.StoredImage;
import com.gachibook.image.UploadedImages;
import com.gachibook.notice.NoticeQuery;
import com.gachibook.program.GuestVisibility;
import com.querydsl.core.Tuple;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.CaseBuilder;
import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** 배너 조회 (010 C-01, A-15, A-16) */
@Repository
@Transactional(readOnly = true)
public class BannerQuery {

    private static final String DISPLAY_ORDER = "displayOrder";

    // GuestVisibility가 쓰는 이름과 겹치지 않게 함
    private static final QCategory linkedCategory = new QCategory("linkedCategory");

    /** @param linkName 연결하지 않았거나 대상이 지워졌으면 null */
    private record Row(Banner banner, StoredImage image, String linkName, boolean targetVisible) {

        BannerStatus statusAt(Instant now) {
            return BannerStatus.of(banner.getPeriod(), targetVisible, now);
        }
    }

    private final JPAQueryFactory queries;
    private final BannerRepository banners;
    private final UploadedImages images;
    private final ImageFiles files;
    private final Clock clock;

    public BannerQuery(EntityManager entityManager, BannerRepository banners, UploadedImages images,
            ImageFiles files, Clock clock) {
        this.queries = new JPAQueryFactory(entityManager);
        this.banners = banners;
        this.images = images;
        this.files = files;
        this.clock = clock;
    }

    /** 지금 홈에 보일 배너 전부 */
    public List<PublicBanner> findLive(Instant now) {
        return select(now).where(banner.startsAt.loe(now), banner.endsAt.gt(now)).fetch().stream()
                .map(BannerQuery::toRow).filter(row -> row.statusAt(now) == BannerStatus.LIVE)
                .map(row -> new PublicBanner(row.banner().getId(), files.find(row.image(), ImageSize.LARGE).url(),
                        row.banner().getAltText(),
                        new PublicBannerLink(row.banner().getLinkType(), row.banner().getLinkId())))
                .toList();
    }

    /** 관리 목록의 한 쪽. 정렬은 순서 하나다 */
    public PageResponse<AdminBanner> findForAdmin(PageQuery page) {
        Pageable pageable = page.toPageable(Set.of(DISPLAY_ORDER), Sort.by(DISPLAY_ORDER));
        if (pageable.getSort().getOrderFor(DISPLAY_ORDER).isDescending()) {
            throw BusinessException.invalidFields(
                    List.of(new ApiError.FieldError("sort", "이 목록에서 쓸 수 없는 정렬입니다.")));
        }
        Instant now = clock.instant();
        List<AdminBanner> items = select(now).offset(pageable.getOffset()).limit(pageable.getPageSize()).fetch()
                .stream().map(row -> toAdmin(toRow(row), ImageSize.SMALL, now)).toList();
        return PageResponse.from(new PageImpl<>(items, pageable, banners.count()));
    }

    /** 관리자가 보는 배너 */
    public AdminBanner getForAdmin(long id) {
        Instant now = clock.instant();
        Tuple row = select(now).where(banner.id.eq(id)).fetchOne();
        if (row == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        return toAdmin(toRow(row), ImageSize.LARGE, now);
    }

    /** 등록 양식의 처음 순서 값. 맨 뒤다 */
    public int getNextDisplayOrder() {
        return Math.min(banners.findLastDisplayOrder() + 1, Banner.LAST_DISPLAY_ORDER);
    }

    // 대상이 지워진 배너도 빠지지 않게 외부 조인
    private JPAQuery<Tuple> select(Instant now) {
        return queries.select(banner, storedImage, program.content.title, linkedCategory.name, notice.title,
                        new CaseBuilder().when(isTargetVisible(now)).then(true).otherwise(false))
                .from(banner)
                .join(storedImage).on(storedImage.id.eq(banner.imageId))
                .leftJoin(program).on(program.id.eq(banner.programId))
                .leftJoin(linkedCategory).on(linkedCategory.id.eq(banner.categoryId))
                .leftJoin(notice).on(notice.id.eq(banner.noticeId))
                .orderBy(banner.displayOrder.asc(), banner.id.asc());
    }

    // 010 research R1: 프로그램은 상세가 보이면 되고 예약 가능한 일정은 보지 않음
    private static BooleanExpression isTargetVisible(Instant now) {
        return banner.linkType.eq(BannerLinkType.NONE)
                .or(banner.linkType.eq(BannerLinkType.PROGRAM).and(GuestVisibility.exceptSchedule()))
                .or(banner.linkType.eq(BannerLinkType.CATEGORY).and(linkedCategory.hidden.isFalse()))
                .or(banner.linkType.eq(BannerLinkType.NOTICE).and(NoticeQuery.isVisibleToGuest(now)));
    }

    private static Row toRow(Tuple row) {
        Banner found = row.get(banner);
        String name = switch (found.getLinkType()) {
            case NONE -> null;
            case PROGRAM -> row.get(program.content.title);
            case CATEGORY -> row.get(linkedCategory.name);
            case NOTICE -> row.get(notice.title);
        };
        return new Row(found, row.get(storedImage), name, Boolean.TRUE.equals(row.get(5, Boolean.class)));
    }

    private AdminBanner toAdmin(Row row, ImageSize size, Instant now) {
        Banner found = row.banner();
        ExposurePeriod period = found.getPeriod();
        return new AdminBanner(found.getId(), images.toView(row.image(), size), found.getAltText(),
                new AdminBannerLink(found.getLinkType(), found.getLinkId(), row.linkName(), row.targetVisible()),
                period.startsAt(), period.endsAt(), found.getDisplayOrder(), row.statusAt(now), found.getVersion());
    }
}
