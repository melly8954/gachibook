package com.gachibook.common.address;

import java.util.List;
import java.util.Optional;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** 코드에 넣어 둔 주소에서만 찾는 구현. 개발 PC와 자동 테스트가 쓴다 */
@Component
@ConditionalOnProperty(name = "gachibook.address.type", havingValue = "sample")
class SampleAddressSearch implements AddressSearch {

    private static final List<AddressResult> ADDRESSES = List.of(
            new AddressResult("서울특별시 종로구 세종대로 175", "서울특별시 종로구 세종로 81-3", "03172", "11110",
                    "서울특별시", "종로구"),
            new AddressResult("서울특별시 중구 세종대로 110", "서울특별시 중구 태평로1가 31", "04524", "11140",
                    "서울특별시", "중구"),
            new AddressResult("서울특별시 마포구 월드컵북로 400", "서울특별시 마포구 상암동 1605", "03925", "11440",
                    "서울특별시", "마포구"),
            new AddressResult("부산광역시 연제구 중앙대로 1001", "부산광역시 연제구 연산동 1000", "47545", "26470",
                    "부산광역시", "연제구"),
            // 시·군·구 이름이 두 단계인 주소
            new AddressResult("경기도 성남시 분당구 불정로 6", "경기도 성남시 분당구 정자동 178-1", "13561", "41135",
                    "경기도", "성남시 분당구"),
            // 시·군·구가 없는 주소
            new AddressResult("세종특별자치시 한누리대로 2130", "세종특별자치시 보람동 640", "30151", "36110",
                    "세종특별자치시", null));

    @Override
    public Found search(String query, int page) {
        String[] words = query.strip().split("\\s+");
        List<AddressResult> all = ADDRESSES.stream().filter(address -> matches(address, words)).toList();
        List<AddressResult> items = all.stream().skip((page - 1L) * PAGE_SIZE).limit(PAGE_SIZE).toList();
        return new Found(items, all.size());
    }

    private static boolean matches(AddressResult address, String[] words) {
        for (String word : words) {
            if (!address.roadAddress().contains(word) && !address.jibunAddress().contains(word)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public Optional<AddressResult> find(String roadAddress) {
        return ADDRESSES.stream().filter(address -> address.roadAddress().equals(roadAddress)).findFirst();
    }
}
