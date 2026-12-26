package com.gachibook.program.schedule;

/** 일정의 상태 (006 H-05, research R5). 저장하지 않고 조회할 때의 시각으로 정한다 */
public enum ScheduleStatus {

    /** 예정. 진행 중인 과정형도 마지막 회차가 시작될 때까지 예정이다 */
    UPCOMING,
    /** 종료 */
    ENDED,
    /** 취소 */
    CANCELLED
}
