package com.gachibook.common.response;

import java.util.List;

/** 오류 코드로 응답할 업무 예외 */
public class BusinessException extends RuntimeException {

    private final ErrorCode code;
    private final String customMessage;
    private final transient Object details;
    private final transient List<ApiError.FieldError> fieldErrors;

    public BusinessException(ErrorCode code) {
        this(code, null, null);
    }

    public BusinessException(ErrorCode code, String message) {
        this(code, message, null);
    }

    public BusinessException(ErrorCode code, String message, Object details) {
        this(code, message, details, null);
    }

    /** message가 null이면 응답하는 영역의 말투에 맞는 기본 문구를 쓴다 */
    protected BusinessException(ErrorCode code, String message, Object details,
            List<ApiError.FieldError> fieldErrors) {
        super(message == null ? code.defaultMessage() : message);
        this.customMessage = message;
        this.code = code;
        this.details = details;
        this.fieldErrors = fieldErrors;
    }

    /** 코드에서 직접 확인한 입력 오류 생성 */
    public static BusinessException invalidFields(List<ApiError.FieldError> fieldErrors) {
        return new BusinessException(ErrorCode.VALIDATION_FAILED, null, null, List.copyOf(fieldErrors));
    }

    public ErrorCode code() {
        return code;
    }

    /** 직접 쓴 문구. 기본 문구를 쓰면 null */
    String customMessage() {
        return customMessage;
    }

    public Object details() {
        return details;
    }

    public List<ApiError.FieldError> fieldErrors() {
        return fieldErrors;
    }
}
