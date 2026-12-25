package com.gachibook.host.profile;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 호스트와 입점 신청이 함께 가지는 호스트 정보 (005 data-model 1장) */
@Embeddable
public class HostInfo {

    static final int INTRO_MAX_LENGTH = 1000;
    static final int BUSINESS_NAME_MAX_LENGTH = 100;

    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private HostKind kind;

    @Column(nullable = false, length = ActivityName.MAX_LENGTH)
    private String activityName;

    @Column(length = INTRO_MAX_LENGTH)
    private String intro;

    @Column(length = 11)
    private String phone;

    @Column(length = BUSINESS_NAME_MAX_LENGTH)
    private String businessName;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = BusinessNumber.LENGTH)
    private String businessNumber;

    protected HostInfo() {
    }

    /** 저장하는 형태로 바꿔 넣는다. 개인이면 상호와 사업자등록번호는 버린다 (005 research R10) */
    public HostInfo(HostKind kind, String activityName, String intro, String phone, String businessName,
            String businessNumber) {
        this.kind = kind;
        this.activityName = ActivityName.normalize(activityName);
        this.intro = intro.strip();
        this.phone = HostPhone.normalize(phone);
        if (kind == HostKind.BUSINESS) {
            this.businessName = businessName.strip();
            this.businessNumber = BusinessNumber.normalize(businessNumber);
        }
    }

    /** 활동명만 있는 정보. 활동명 변경 요청이 쓴다 */
    public static HostInfo nameOnly(String activityName) {
        HostInfo info = new HostInfo();
        info.activityName = ActivityName.normalize(activityName);
        return info;
    }

    /** 활동명만 바꾼 정보 */
    HostInfo withActivityName(String newName) {
        return new HostInfo(kind, newName, intro, phone, businessName, businessNumber);
    }

    public HostKind getKind() {
        return kind;
    }

    public String getActivityName() {
        return activityName;
    }

    public String getIntro() {
        return intro;
    }

    public String getPhone() {
        return phone;
    }

    public String getBusinessName() {
        return businessName;
    }

    public String getBusinessNumber() {
        return businessNumber;
    }
}
