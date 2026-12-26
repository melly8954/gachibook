package com.gachibook.program;

import com.gachibook.common.address.AddressResult;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 주소 검색으로 확인한 장소. 우편번호와 지역은 서버가 정한다 (006 research R7) */
@Embeddable
public class ProgramPlace {

    static final int ROAD_ADDRESS_MAX_LENGTH = 200;

    @Column(length = ROAD_ADDRESS_MAX_LENGTH)
    private String roadAddress;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 5)
    private String zipCode;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 5)
    private String regionCode;

    @Column(length = 30)
    private String sido;

    @Column(length = 50)
    private String sigungu;

    protected ProgramPlace() {
    }

    ProgramPlace(AddressResult address) {
        this.roadAddress = address.roadAddress();
        this.zipCode = address.zipCode();
        this.regionCode = address.regionCode();
        this.sido = address.sido();
        this.sigungu = address.sigungu();
    }

    public String getRoadAddress() {
        return roadAddress;
    }

    public String getZipCode() {
        return zipCode;
    }

    public String getRegionCode() {
        return regionCode;
    }

    public String getSido() {
        return sido;
    }

    /** 시·군·구가 없는 지역(세종)이면 null */
    public String getSigungu() {
        return sigungu;
    }

    /** 손님에게 보이는 지역 이름. 시·군·구가 없는 지역은 시·도다 (007 research R9) */
    public String getRegionName() {
        return sigungu == null ? sido : sigungu;
    }
}
