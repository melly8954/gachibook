package com.gachibook.program.search;

import java.util.Arrays;
import java.util.Optional;

/** 손님 목록의 정렬 (007 research R4). 값이 같으면 모두 번호가 큰 것이 먼저다 */
enum ProgramSort {

    /** 신청 가능한 일정이 있는 프로그램을 먼저, 그다음 가까운 일정순 */
    SCHEDULE("schedule,asc"),
    PUBLISHED_AT("publishedAt,desc"),
    PRICE_ASC("price,asc"),
    PRICE_DESC("price,desc");

    private final String text;

    ProgramSort(String text) {
        this.text = text;
    }

    /** 요청과 커서에 적는 값 */
    String text() {
        return text;
    }

    static Optional<ProgramSort> find(String text) {
        return Arrays.stream(values()).filter(sort -> sort.text.equals(text)).findFirst();
    }
}
