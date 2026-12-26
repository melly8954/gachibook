package com.gachibook.common.address;

/** 주소를 찾지 못한 것이 아니라 검색 자체가 실패했을 때의 예외. 로그에 남으므로 요청 주소와 승인키를 담지 않는다 */
public class AddressSearchException extends RuntimeException {

    public AddressSearchException(String message) {
        super(message);
    }
}
