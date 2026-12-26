package com.gachibook.program;

/** 호스트에게 보이는 프로그램 상태. 운영자 비공개는 저장한 상태보다 먼저 보인다 (006 research R1) */
public enum ProgramDisplayStatus {

    DRAFT,
    PUBLIC,
    PRIVATE,
    /** 운영자 비공개 */
    OPERATOR_HIDDEN
}
