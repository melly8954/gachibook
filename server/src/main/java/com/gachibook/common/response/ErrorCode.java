package com.gachibook.common.response;

import org.springframework.http.HttpStatus;

/**
 * API 오류 코드
 *
 * <p>코드 정의의 원천이다. 공통 코드는 접두어 없이, 기능별 코드는 {@code <기능>_<사유>}로 더한다(001 research R6).
 */
public enum ErrorCode {

    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "입력한 내용을 확인해 주세요."),
    BAD_REQUEST(HttpStatus.BAD_REQUEST, "요청을 처리할 수 없어요. 입력한 내용을 확인해 주세요."),
    IMAGE_INVALID_TYPE(HttpStatus.BAD_REQUEST, "JPG, PNG, WEBP 사진만 올릴 수 있어요."),
    IMAGE_TOO_LARGE_DIMENSION(HttpStatus.BAD_REQUEST, "사진의 가로와 세로는 각각 8,000픽셀 이하여야 해요."),
    IMAGE_TOO_LARGE(HttpStatus.CONTENT_TOO_LARGE, "사진 용량이 너무 커요. 더 작은 사진을 올려 주세요."),
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "로그인이 필요해요."),
    FORBIDDEN(HttpStatus.FORBIDDEN, "이 기능을 쓸 권한이 없어요."),
    CSRF_INVALID(HttpStatus.FORBIDDEN, "요청을 확인하지 못했어요. 다시 시도해 주세요."),
    NOT_FOUND(HttpStatus.NOT_FOUND, "찾을 수 없어요."),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "지원하지 않는 요청이에요."),
    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "지원하지 않는 형식이에요."),
    CONFLICT_MODIFIED(HttpStatus.CONFLICT, "다른 사용자가 먼저 수정했어요. 다시 불러온 뒤 수정해 주세요."),
    ALREADY_PROCESSED(HttpStatus.CONFLICT, "이미 처리된 건이에요."),
    CATEGORY_NAME_DUPLICATED(HttpStatus.UNPROCESSABLE_CONTENT, "같은 이름의 카테고리가 있습니다. 다른 이름을 입력해 주세요."),
    PRICE_RANGE_OVERLAPPED(HttpStatus.UNPROCESSABLE_CONTENT, "다른 가격 구간과 겹칩니다. 하한과 상한을 확인해 주세요."),
    TERMS_UPCOMING_EXISTS(HttpStatus.UNPROCESSABLE_CONTENT, "시행 예정 버전이 이미 있습니다. 그 버전을 고쳐 주세요."),
    TERMS_ALREADY_EFFECTIVE(HttpStatus.UNPROCESSABLE_CONTENT, "이미 시행된 버전은 고치거나 지울 수 없습니다. 새 버전을 등록해 주세요."),
    TERMS_OUTDATED(HttpStatus.UNPROCESSABLE_CONTENT, "약관이 바뀌었어요. 새 약관을 확인하고 다시 동의해 주세요."),
    /** 일시 장애로 판단되면 상태만 503으로 바꿔 쓴다 */
    TEMPORARY_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "일시적인 오류가 생겼어요. 잠시 뒤 다시 시도해 주세요.");

    private final HttpStatus status;
    private final String defaultMessage;

    ErrorCode(HttpStatus status, String defaultMessage) {
        this.status = status;
        this.defaultMessage = defaultMessage;
    }

    public HttpStatus status() {
        return status;
    }

    public String defaultMessage() {
        return defaultMessage;
    }
}
