package com.gachibook.common.address;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** 주소 검색 설정. 승인키는 환경 변수로만 받는다 (006 research R7) */
@ConfigurationProperties("gachibook.address")
public record AddressProperties(String jusoApiKey) {

    // 키가 로그에 남지 않게 함
    @Override
    public String toString() {
        return "AddressProperties[가림]";
    }
}
