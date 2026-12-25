package com.gachibook.host.profile;

/** 구분과 사업자 정보가 맞는지 함께 확인할 요청의 값 */
interface BusinessFields {

    HostKind kind();

    String businessName();

    String businessNumber();
}
