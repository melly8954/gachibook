package com.gachibook.home.recommend;

/** 추천 줄이 홈에 보이는지와 안 보이는 이유. 위에서부터 처음 맞는 것이다 (010 research R7) */
public enum RecommendationStatus {

    /** 삭제된 프로그램 */
    DELETED,
    /** 운영자가 비공개 */
    OPERATOR_HIDDEN,
    /** 호스트가 비공개 */
    PRIVATE,
    /** 숨긴 카테고리 */
    CATEGORY_HIDDEN,
    /** 노출 기간이 끝남 */
    ENDED,
    /** 노출 기간 시작 전 */
    UPCOMING,
    /** 예약 가능한 일정 없음 */
    NO_SCHEDULE,
    /** 앞에 보이는 프로그램이 이미 정해진 수만큼 있음 */
    OVER_LIMIT,
    /** 홈에 보임 */
    LIVE
}
