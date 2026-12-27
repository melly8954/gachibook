package com.gachibook.home.banner;

import com.gachibook.common.persistence.MutableEntity;
import com.gachibook.home.ExposurePeriod;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.Instant;
import org.hibernate.annotations.DynamicUpdate;

/**
 * 배너 (010 data-model 3장)
 *
 * <p>대상이 지워지면 DB가 번호를 비운다. 읽은 뒤에 비워진 번호를 되살려 쓰지 않게 바뀐 열만 저장한다.
 */
@Entity
@DynamicUpdate
public class Banner extends MutableEntity {

    static final int ALT_TEXT_MAX_LENGTH = 100;
    static final int LAST_DISPLAY_ORDER = 9999;

    @Column(nullable = false)
    private long imageId;

    @Column(nullable = false, length = ALT_TEXT_MAX_LENGTH)
    private String altText;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private BannerLinkType linkType;

    // 종류에 맞는 하나만 값이 있음
    private Long programId;

    private Long categoryId;

    private Long noticeId;

    @Column(nullable = false)
    private Instant startsAt;

    @Column(nullable = false)
    private Instant endsAt;

    @Column(nullable = false)
    private int displayOrder;

    protected Banner() {
    }

    Banner(long imageId, String altText, BannerLinkType linkType, Long linkId, ExposurePeriod period,
            int displayOrder) {
        write(imageId, altText, linkType, linkId, period, displayOrder);
    }

    void write(long imageId, String altText, BannerLinkType linkType, Long linkId, ExposurePeriod period,
            int displayOrder) {
        this.imageId = imageId;
        this.altText = altText;
        this.linkType = linkType;
        this.programId = linkType == BannerLinkType.PROGRAM ? linkId : null;
        this.categoryId = linkType == BannerLinkType.CATEGORY ? linkId : null;
        this.noticeId = linkType == BannerLinkType.NOTICE ? linkId : null;
        this.startsAt = period.startsAt();
        this.endsAt = period.endsAt();
        this.displayOrder = displayOrder;
    }

    public long getImageId() {
        return imageId;
    }

    public String getAltText() {
        return altText;
    }

    public BannerLinkType getLinkType() {
        return linkType;
    }

    /** 연결한 대상의 번호. 연결하지 않았거나 대상이 지워졌으면 null */
    public Long getLinkId() {
        return switch (linkType) {
            case NONE -> null;
            case PROGRAM -> programId;
            case CATEGORY -> categoryId;
            case NOTICE -> noticeId;
        };
    }

    public ExposurePeriod getPeriod() {
        return new ExposurePeriod(startsAt, endsAt);
    }

    public int getDisplayOrder() {
        return displayOrder;
    }
}
