package com.gachibook.home.banner;

import com.gachibook.audit.action.ActionRecorder;
import com.gachibook.audit.action.AuditAction;
import com.gachibook.audit.action.AuditChanges;
import com.gachibook.audit.action.AuditTarget;
import com.gachibook.audit.action.AuditValues;
import com.gachibook.category.CategoryRepository;
import com.gachibook.common.export.ValueName;
import com.gachibook.common.persistence.VersionCheck;
import com.gachibook.common.response.ApiError.FieldError;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.common.time.KoreanDateTime;
import com.gachibook.home.ExposurePeriod;
import com.gachibook.home.banner.AdminBanner.AdminBannerLink;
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
 * <p>작업 기록을 같은 트랜잭션에 남기도록(012 FR-006) 변경은 공개 메서드에서만 하고, 메서드 하나가 트랜잭션 하나다.
 */
@Service
public class BannerService {

    private final BannerRepository banners;
    private final BannerQuery query;
    private final StoredImageRepository images;
    private final ProgramRepository programs;
    private final CategoryRepository categories;
    private final NoticeRepository notices;
    private final ActionRecorder audit;

    public BannerService(BannerRepository banners, BannerQuery query, StoredImageRepository images,
            ProgramRepository programs, CategoryRepository categories, NoticeRepository notices,
            ActionRecorder audit) {
        this.banners = banners;
        this.query = query;
        this.images = images;
        this.programs = programs;
        this.categories = categories;
        this.notices = notices;
        this.audit = audit;
    }

    /** 등록 */
    @Transactional
    public AdminBanner create(BannerForm form, long operatorId) {
        ExposurePeriod period = check(form, true);
        AdminBanner created = save(new Banner(form.imageId(), form.altText(), form.linkType(), form.linkId(), period,
                form.displayOrder()));
        audit.record(operatorId, AuditAction.BANNER_CREATED, target(created), AuditChanges.created(valuesOf(created)));
        return created;
    }

    /** 수정. 대상을 바꾸지 않으면 그사이 연결할 수 없게 된 대상이어도 받는다 */
    @Transactional
    public AdminBanner update(long id, BannerForm form, long operatorId) {
        if (form.version() == null) {
            throw BusinessException.invalidFields(
                    List.of(new FieldError("version", "화면에서 본 버전이 필요합니다.")));
        }
        Banner banner = find(id, form.version());
        boolean linkChanged = form.linkType() != banner.getLinkType()
                || !Objects.equals(form.linkId(), banner.getLinkId());
        ExposurePeriod period = check(form, linkChanged);
        AuditValues before = valuesOf(query.getForAdmin(id));
        banner.write(form.imageId(), form.altText(), form.linkType(), form.linkId(), period, form.displayOrder());
        AdminBanner updated = save(banner);
        audit.record(operatorId, AuditAction.BANNER_UPDATED, target(updated),
                AuditChanges.between(before, valuesOf(updated)));
        return updated;
    }

    /** 삭제 */
    @Transactional
    public void delete(long id, long version, long operatorId) {
        Banner banner = find(id, version);
        AdminBanner deleted = query.getForAdmin(id);
        banners.delete(banner);
        audit.record(operatorId, AuditAction.BANNER_DELETED, target(deleted), AuditChanges.deleted(valuesOf(deleted)));
    }

    private static AuditTarget target(AdminBanner banner) {
        return AuditTarget.of(banner.id(), banner.altText());
    }

    private static AuditValues valuesOf(AdminBanner banner) {
        return new AuditValues().add("이미지 번호", String.valueOf(banner.image().imageId()))
                .add("이미지 설명 문구", banner.altText()).add("연결 대상", nameOf(banner.link()))
                .add("노출 시작", KoreanDateTime.forAdmin(banner.startsAt()))
                .add("노출 끝", KoreanDateTime.forAdmin(banner.endsAt()))
                .add("순서", String.valueOf(banner.displayOrder()));
    }

    private static String nameOf(AdminBannerLink link) {
        String type = ValueName.ofBannerLink(link.type());
        if (link.type() == BannerLinkType.NONE) {
            return type;
        }
        return type + ": " + (link.name() == null ? "지워짐" : link.name());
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
