package com.gachibook.common.address;

/**
 * 찾은 주소
 *
 * @param regionCode 시·군·구 코드 5자리
 * @param sigungu 시·군·구 이름. 없는 지역(세종)이면 null
 */
public record AddressResult(String roadAddress, String jibunAddress, String zipCode, String regionCode, String sido,
        String sigungu) {
}
