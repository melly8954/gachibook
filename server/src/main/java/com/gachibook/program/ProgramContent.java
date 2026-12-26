package com.gachibook.program;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/** 호스트가 입력하는 프로그램 내용 (006 data-model 1장). 고치지 않고 통째로 바꾼다. 작성 중에는 제목 말고는 null일 수 있다 */
@Embeddable
public class ProgramContent {

    static final int TITLE_MAX_LENGTH = 60;
    static final int INTRO_MAX_LENGTH = 3000;
    static final int DETAIL_ADDRESS_MAX_LENGTH = 100;
    static final int SUPPLIES_MAX_LENGTH = 1000;

    @Column(nullable = false, length = TITLE_MAX_LENGTH)
    private String title;

    @Column(length = INTRO_MAX_LENGTH)
    private String intro;

    private Long categoryId;

    @Column(length = DETAIL_ADDRESS_MAX_LENGTH)
    private String detailAddress;

    private Integer price;

    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private ProgramType type;

    @Enumerated(EnumType.STRING)
    @Column(length = 12)
    private ProgramLevel level;

    private Integer durationMinutes;

    @Column(length = SUPPLIES_MAX_LENGTH)
    private String inclusions;

    @Column(length = SUPPLIES_MAX_LENGTH)
    private String materials;

    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private ConfirmMode confirmMode;

    private Integer maxPartySize;

    private Integer bookingCloseHours;

    protected ProgramContent() {
    }

    ProgramContent(String title, String intro, Long categoryId, String detailAddress, Integer price, ProgramType type,
            ProgramLevel level, Integer durationMinutes, String inclusions, String materials, ConfirmMode confirmMode,
            Integer maxPartySize, Integer bookingCloseHours) {
        this.title = title;
        this.intro = intro;
        this.categoryId = categoryId;
        this.detailAddress = detailAddress;
        this.price = price;
        this.type = type;
        this.level = level;
        this.durationMinutes = durationMinutes;
        this.inclusions = inclusions;
        this.materials = materials;
        this.confirmMode = confirmMode;
        this.maxPartySize = maxPartySize;
        this.bookingCloseHours = bookingCloseHours;
    }

    /** 지난 예약에 필요한 것만 남긴 내용 (006 research R9) */
    ProgramContent toRecord() {
        return new ProgramContent(title, null, null, null, null, type, null, durationMinutes, null, null, null, null,
                null);
    }

    public String getTitle() {
        return title;
    }

    public String getIntro() {
        return intro;
    }

    public Long getCategoryId() {
        return categoryId;
    }

    public String getDetailAddress() {
        return detailAddress;
    }

    public Integer getPrice() {
        return price;
    }

    public ProgramType getType() {
        return type;
    }

    public ProgramLevel getLevel() {
        return level;
    }

    public Integer getDurationMinutes() {
        return durationMinutes;
    }

    public String getInclusions() {
        return inclusions;
    }

    public String getMaterials() {
        return materials;
    }

    public ConfirmMode getConfirmMode() {
        return confirmMode;
    }

    public Integer getMaxPartySize() {
        return maxPartySize;
    }

    public Integer getBookingCloseHours() {
        return bookingCloseHours;
    }
}
