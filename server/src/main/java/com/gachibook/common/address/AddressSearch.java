package com.gachibook.common.address;

import java.util.List;
import java.util.Optional;

/** 도로명주소 검색. 구현은 gachibook.address.type 설정으로 고른다 (006 research R7) */
public interface AddressSearch {

    int PAGE_SIZE = 10;

    /** 검색 결과의 한 쪽 */
    record Found(List<AddressResult> items, long totalElements) {
    }

    /**
     * 주소 검색. 한 쪽은 {@link #PAGE_SIZE}개다
     *
     * @param page 1부터 센다
     * @throws AddressSearchException 외부 서비스가 실패하거나 늦을 때
     */
    Found search(String query, int page);

    /**
     * 도로명주소가 똑같은 주소 하나 찾기. 고른 주소의 우편번호와 지역을 서버가 정하는 데 쓴다
     *
     * @throws AddressSearchException 외부 서비스가 실패하거나 늦을 때
     */
    Optional<AddressResult> find(String roadAddress);
}
