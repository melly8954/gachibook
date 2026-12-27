package com.gachibook.home.banner;

import com.gachibook.category.CategoryRepository;
import com.gachibook.common.persistence.VersionCheck;
import com.gachibook.common.response.ApiError.FieldError;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.home.ExposurePeriod;
import com.gachibook.image.ImagePurpose;
import com.gachibook.image.StoredImageRepository;
import com.gachibook.notice.NoticeRepository;
import com.gachibook.program.ProgramRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 배너의 변경 (010 FR-001, A-16)
 *
 * <p>012가 같은 트랜잭션에 작업 기록을 더할 수 있게 변경은 공개 메서드에서만 하고, 메서드 하나가 트랜잭션 하나다.
 */
@Service
public class BannerService {

    private final BannerRepository banners;
    private final BannerQuery query;
    private final StoredImageRepository images;
    private final ProgramRepository programs;
    private final CategoryRepository categories;
    private final NoticeRepository notices;

    public BannerService(BannerRepository banners, BannerQuery query, StoredImageRepository images,
            ProgramRepository programs, CategoryRepository categories, NoticeRepository notices) {
        this.banners = banners;
        this.query = query;
        this.images = images;
        this.programs = programs;
        this.categories = categories;
        this.notices = notices;
    }

    /** 등록 */
    @Transactional
    public AdminBanner create(BannerForm form) {
        ExposurePeriod period = check(form, true);
        return save(new Banner(form.imageId(), form.altText(), form.linkType(), form.linkId(), period,
                form.displayOrder()));
    }

    /** 수정. 대상을 바꾸지 않으면 그사이 연결할 수 없게 된 대상이어도 받는다 */
    @Transactional
    public AdminBanner update(long id, BannerForm form) {
        if (form.version() == null) {
            throw BusinessException.invalidFields(
                    List.of(new FieldError("version", "화면에서 본 버전이 필요합니다.")));
        }
        Banner banner = find(id, form.version());
        boolean linkChanged = form.linkType() != banner.getLinkType()
                || !Objects.equals(form.linkId(), banner.getLinkId());
        ExposurePeriod period = check(form, linkChanged);
        banner.write(form.imageId(), form.altText(), form.linkType(), form.linkId(), period, form.displayOrder());
        return save(banner);
    }

    /** 삭제 */
    @Transactional
    public void delete(long id, long version) {
        banners.delete(find(id, version));
    }

    private Banner find(long id, long version) {
        Banner banner = banners.findById(id).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        VersionCheck.requireSame(banner, version);
        return banner;
    }

    // 응답에 올라간 버전을 담기 위해 먼저 저장
    private AdminBanner save(Banner banner) {
        return query.getForAdmin(banners.saveAndFlush(banner).getId());
    }

    private ExposurePeriod check(BannerForm form, boolean linkChanged) {
        List<FieldError> errors = new ArrayList<>();
        // 이 용도로는 운영자만 올릴 수 있어 올린 사람은 확인하지 않음 (010 research R5)
        if (images.findForAttach(form.imageId()).filter(image -> image.getPurpose() == ImagePurpose.BANNER)
                .isEmpty()) {
            errors.add(new FieldError("imageId", "쓸 수 없는 이미지입니다. 이미지를 다시 올려 주십시오."));
        }
        if (linkChanged && !lockLinkable(form.linkType(), form.linkId())) {
            errors.add(new FieldError("linkId", "연결할 수 없는 대상입니다. 다시 골라 주십시오."));
        }
        ExposurePeriod period = new ExposurePeriod(form.startsAt(), form.endsAt());
        period.check(errors);
        if (!errors.isEmpty()) {
            throw BusinessException.invalidFields(errors);
        }
        return period;
    }

    // 저장하는 사이에 지워지지 않게 잠금. 지금 손님에게 보이지 않는 것도 연결할 수 있다 (010 research R10)
    private boolean lockLinkable(BannerLinkType type, Long id) {
        if (type == BannerLinkType.NONE || id == null) {
            return type == BannerLinkType.NONE && id == null;
        }
        return switch (type) {
            case PROGRAM -> programs.findFeaturableForShare(id).isPresent();
            case CATEGORY -> categories.findForShare(id).isPresent();
            case NOTICE -> notices.findForAllForShare(id).isPresent();
            case NONE -> false;
        };
    }
}
