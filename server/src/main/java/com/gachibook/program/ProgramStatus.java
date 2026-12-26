package com.gachibook.program;

/** 저장하는 프로그램 상태. 공개하면 작성 중으로 돌아가지 않는다 (006 research R1) */
public enum ProgramStatus {

    /** 작성 중 */
    DRAFT,
    /** 공개 */
    PUBLIC,
    /** 비공개 */
    PRIVATE
}
