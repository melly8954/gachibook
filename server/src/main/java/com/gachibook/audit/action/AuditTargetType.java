package com.gachibook.audit.action;

/** 작업 기록의 대상 종류 (012 data-model 1장) */
public enum AuditTargetType {
    HOST,
    PROGRAM,
    CATEGORY,
    TERMS,
    PRICE_RANGE,
    BANNER,
    RECOMMENDATION,
    NOTICE,
    OPERATOR,
    AUDIT_MONTH
}
