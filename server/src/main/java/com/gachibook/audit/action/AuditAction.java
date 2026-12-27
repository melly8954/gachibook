package com.gachibook.audit.action;

/** 작업 기록의 작업 종류 (012 data-model 1장). 화면에 보이는 이름은 packages/shared에 있다 */
public enum AuditAction {

    HOST_APPLICATION_APPROVED(AuditTargetType.HOST),
    HOST_APPLICATION_REJECTED(AuditTargetType.HOST),
    HOST_NAME_CHANGE_APPROVED(AuditTargetType.HOST),
    HOST_NAME_CHANGE_REJECTED(AuditTargetType.HOST),
    HOST_SUSPENDED(AuditTargetType.HOST),
    HOST_RELEASED(AuditTargetType.HOST),
    PROGRAM_HIDDEN(AuditTargetType.PROGRAM),
    PROGRAM_HIDING_RELEASED(AuditTargetType.PROGRAM),
    CATEGORY_CREATED(AuditTargetType.CATEGORY),
    CATEGORY_UPDATED(AuditTargetType.CATEGORY),
    CATEGORY_REORDERED(AuditTargetType.CATEGORY),
    CATEGORY_DELETED(AuditTargetType.CATEGORY),
    TERMS_CREATED(AuditTargetType.TERMS),
    TERMS_UPDATED(AuditTargetType.TERMS),
    TERMS_DELETED(AuditTargetType.TERMS),
    PRICE_RANGE_CREATED(AuditTargetType.PRICE_RANGE),
    PRICE_RANGE_UPDATED(AuditTargetType.PRICE_RANGE),
    PRICE_RANGE_REORDERED(AuditTargetType.PRICE_RANGE),
    PRICE_RANGE_DELETED(AuditTargetType.PRICE_RANGE),
    BANNER_CREATED(AuditTargetType.BANNER),
    BANNER_UPDATED(AuditTargetType.BANNER),
    BANNER_DELETED(AuditTargetType.BANNER),
    RECOMMENDATION_CREATED(AuditTargetType.RECOMMENDATION),
    RECOMMENDATION_UPDATED(AuditTargetType.RECOMMENDATION),
    RECOMMENDATION_REORDERED(AuditTargetType.RECOMMENDATION),
    RECOMMENDATION_DELETED(AuditTargetType.RECOMMENDATION),
    NOTICE_CREATED(AuditTargetType.NOTICE),
    NOTICE_UPDATED(AuditTargetType.NOTICE),
    NOTICE_HIDDEN(AuditTargetType.NOTICE),
    NOTICE_SHOWN(AuditTargetType.NOTICE),
    NOTICE_DELETED(AuditTargetType.NOTICE),
    OPERATOR_CREATED(AuditTargetType.OPERATOR),
    OPERATOR_UPDATED(AuditTargetType.OPERATOR),
    OPERATOR_DEACTIVATED(AuditTargetType.OPERATOR),
    OPERATOR_ACTIVATED(AuditTargetType.OPERATOR),
    OPERATOR_PASSWORD_RESET(AuditTargetType.OPERATOR),
    OPERATOR_OTP_RESET(AuditTargetType.OPERATOR),
    AUDIT_CHECKED(AuditTargetType.AUDIT_MONTH);

    private final AuditTargetType targetType;

    AuditAction(AuditTargetType targetType) {
        this.targetType = targetType;
    }

    AuditTargetType targetType() {
        return targetType;
    }
}
