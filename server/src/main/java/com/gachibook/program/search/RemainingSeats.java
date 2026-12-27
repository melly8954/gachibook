package com.gachibook.program.search;

/** 카드와 상세에 쓰는 잔여석 (007 research R1). 목록 조회식의 신청 가능 조건과 같아야 한다 */
final class RemainingSeats {

    private RemainingSeats() {
    }

    /** @param taken 활성 예약이 차지한 인원 */
    static int of(int capacity, int taken) {
        return capacity - taken;
    }
}
