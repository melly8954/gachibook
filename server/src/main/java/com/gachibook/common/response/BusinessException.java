package com.gachibook.common.response;

import java.util.List;

/** 오류 코드로 응답할 업무 예외 */
public class BusinessException extends RuntimeException {

    private final ErrorCode code;
    private final transient Object details;
    private final transient List<ApiError.FieldError> fieldErrors;

    public BusinessException(ErrorCode code) {
        this(code, code.defaultMessage(), null);
    }

    public BusinessException(ErrorCode code, String message) {
        this(code, message, null);
    }

    public BusinessException(ErrorCode code, String message, Object details) {
        this(code, message, details, null);
    }

    private BusinessException(ErrorCode code, String message, Object details, List<ApiError.FieldError> fieldErrors) {
        super(message);
        this.code = code;
        this.details = details;
        this.fieldErrors = fieldErrors;
    }

    /** 코드에서 직접 확인한 입력 오류 생성 */
    public static BusinessException invalidFields(List<ApiError.FieldError> fieldErrors) {
        return new BusinessException(ErrorCode.VALIDATION_FAILED, ErrorCode.VALIDATION_FAILED.defaultMessage(),
                null, List.copyOf(fieldErrors));
    }

    public ErrorCode code() {
        return code;
    }

    public Object details() {
        return details;
    }

    public List<ApiError.FieldError> fieldErrors() {
        return fieldErrors;
    }
}
