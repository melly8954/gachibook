package com.gachibook.common.response;

import org.springframework.http.HttpStatus;

/**
 * API 오류 코드
 *
 * <p>코드 정의의 원천이다. 공통 코드는 접두어 없이, 기능별 코드는 {@code <기능>_<사유>}로 더한다(001 research R6).
 */
public enum ErrorCode {

    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "입력한 내용을 확인해 주세요.",
            "입력한 내용을 확인해 주십시오."),
    BAD_REQUEST(HttpStatus.BAD_REQUEST, "요청을 처리할 수 없어요. 입력한 내용을 확인해 주세요.",
            "요청을 처리할 수 없습니다. 입력한 내용을 확인해 주십시오."),
    IMAGE_INVALID_TYPE(HttpStatus.BAD_REQUEST, "JPG, PNG, WEBP 사진만 올릴 수 있어요.",
            "JPG, PNG, WEBP 사진만 올릴 수 있습니다."),
    IMAGE_TOO_LARGE_DIMENSION(HttpStatus.BAD_REQUEST, "사진의 가로와 세로는 각각 8,000픽셀 이하여야 해요.",
            "사진의 가로와 세로는 각각 8,000픽셀 이하여야 합니다."),
    IMAGE_TOO_LARGE(HttpStatus.CONTENT_TOO_LARGE, "사진 용량이 너무 커요. 더 작은 사진을 올려 주세요.",
            "사진 용량이 너무 큽니다. 더 작은 사진을 올려 주십시오."),
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "로그인이 필요해요.",
            "로그인이 필요합니다."),
    FORBIDDEN(HttpStatus.FORBIDDEN, "이 기능을 쓸 권한이 없어요.",
            "이 기능을 쓸 권한이 없습니다."),
    CSRF_INVALID(HttpStatus.FORBIDDEN, "요청을 확인하지 못했어요. 다시 시도해 주세요.",
            "요청을 확인하지 못했습니다. 다시 시도해 주십시오."),
    NOT_FOUND(HttpStatus.NOT_FOUND, "찾을 수 없어요.",
            "찾을 수 없습니다."),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "지원하지 않는 요청이에요.",
            "지원하지 않는 요청입니다."),
    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "지원하지 않는 형식이에요.",
            "지원하지 않는 형식입니다."),
    CONFLICT_MODIFIED(HttpStatus.CONFLICT, "다른 사용자가 먼저 수정했어요. 다시 불러온 뒤 수정해 주세요.",
            "다른 사용자가 먼저 수정했습니다. 다시 불러온 뒤 수정해 주십시오."),
    ALREADY_PROCESSED(HttpStatus.CONFLICT, "이미 처리된 건이에요.",
            "이미 처리된 건입니다."),
    CATEGORY_NAME_DUPLICATED(HttpStatus.UNPROCESSABLE_CONTENT, "같은 이름의 카테고리가 있어요. 다른 이름을 입력해 주세요.",
            "같은 이름의 카테고리가 있습니다. 다른 이름을 입력해 주십시오."),
    PRICE_RANGE_OVERLAPPED(HttpStatus.UNPROCESSABLE_CONTENT, "다른 가격 구간과 겹쳐요. 하한과 상한을 확인해 주세요.",
            "다른 가격 구간과 겹칩니다. 하한과 상한을 확인해 주십시오."),
    TERMS_UPCOMING_EXISTS(HttpStatus.UNPROCESSABLE_CONTENT, "시행 예정 버전이 이미 있어요. 그 버전을 고쳐 주세요.",
            "시행 예정 버전이 이미 있습니다. 그 버전을 고쳐 주십시오."),
    TERMS_ALREADY_EFFECTIVE(HttpStatus.UNPROCESSABLE_CONTENT, "이미 시행된 버전은 고치거나 지울 수 없어요. 새 버전을 등록해 주세요.",
            "이미 시행된 버전은 고치거나 지울 수 없습니다. 새 버전을 등록해 주십시오."),
    TERMS_OUTDATED(HttpStatus.UNPROCESSABLE_CONTENT, "약관이 바뀌었어요. 새 약관을 확인하고 다시 동의해 주세요.",
            "약관이 바뀌었습니다. 새 약관을 확인하고 다시 동의해 주십시오."),
    LOGIN_FAILED(HttpStatus.UNPROCESSABLE_CONTENT, "이메일이나 비밀번호가 맞지 않아요. 다시 입력해 주세요.",
            "이메일이나 비밀번호가 맞지 않습니다. 다시 입력해 주십시오."),
    LOGIN_BLOCKED(HttpStatus.TOO_MANY_REQUESTS, "여러 번 틀려 잠시 로그인할 수 없어요. 나중에 다시 시도해 주세요.",
            "여러 번 틀려 잠시 로그인할 수 없습니다. 나중에 다시 시도해 주십시오."),
    MAIL_SEND_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "메일을 너무 자주 요청했어요. 잠시 뒤 다시 시도해 주세요.",
            "메일을 너무 자주 요청했습니다. 잠시 뒤 다시 시도해 주십시오."),
    SIGNUP_CODE_INVALID(HttpStatus.UNPROCESSABLE_CONTENT, "인증 코드가 맞지 않거나 더 쓸 수 없어요. 코드를 확인하거나 새로 받아 주세요.",
            "인증 코드가 맞지 않거나 더 쓸 수 없습니다. 코드를 확인하거나 새로 받아 주십시오."),
    SIGNUP_EMAIL_TAKEN(HttpStatus.UNPROCESSABLE_CONTENT, "이미 가입한 이메일이에요. 로그인해 주세요.",
            "이미 가입한 이메일입니다. 로그인해 주십시오."),
    SIGNUP_VERIFICATION_EXPIRED(HttpStatus.UNPROCESSABLE_CONTENT, "이메일 인증 시간이 지났어요. 다시 인증해 주세요.",
            "이메일 인증 시간이 지났습니다. 다시 인증해 주십시오."),
    SIGNUP_WITHDRAWAL_PENDING(HttpStatus.UNPROCESSABLE_CONTENT,
            "탈퇴 처리 중인 계정이 있는 이메일이에요. 로그인하면 탈퇴를 철회할 수 있어요.",
            "탈퇴 처리 중인 계정이 있는 이메일입니다. 로그인하면 탈퇴를 철회할 수 있습니다."),
    MEMBER_WITHDRAWAL_PENDING(HttpStatus.UNPROCESSABLE_CONTENT, "탈퇴 처리 중인 계정이에요. 탈퇴를 철회하면 다시 쓸 수 있어요.",
            "탈퇴 처리 중인 계정입니다. 탈퇴를 철회하면 다시 쓸 수 있습니다."),
    MEMBER_WITHDRAWAL_BLOCKED(HttpStatus.UNPROCESSABLE_CONTENT, "지금은 탈퇴할 수 없어요.", "지금은 탈퇴할 수 없습니다."),
    PASSWORD_RESET_LINK_INVALID(HttpStatus.UNPROCESSABLE_CONTENT,
            "링크가 만료되었거나 이미 쓰였어요. 재설정 메일을 다시 요청해 주세요.",
            "링크가 만료되었거나 이미 쓰였습니다. 재설정 메일을 다시 요청해 주십시오."),
    OPERATOR_INACTIVE(HttpStatus.UNPROCESSABLE_CONTENT, "비활성화된 계정이에요. 최고 관리자에게 문의해 주세요.",
            "비활성화된 계정입니다. 최고 관리자에게 문의해 주십시오."),
    OPERATOR_TEMP_PASSWORD_EXPIRED(HttpStatus.UNPROCESSABLE_CONTENT,
            "임시 비밀번호의 사용 기한이 지났어요. 최고 관리자에게 다시 초기화를 요청해 주세요.",
            "임시 비밀번호의 사용 기한이 지났습니다. 최고 관리자에게 다시 초기화를 요청해 주십시오."),
    OPERATOR_OTP_INVALID(HttpStatus.UNPROCESSABLE_CONTENT, "인증 코드가 맞지 않아요. 인증 앱의 새 코드를 입력해 주세요.",
            "인증 코드가 맞지 않습니다. 인증 앱의 새 코드를 입력해 주십시오."),
    OPERATOR_SELF_CHANGE_DENIED(HttpStatus.UNPROCESSABLE_CONTENT, "자기 계정에는 할 수 없는 작업이에요.",
            "자기 계정에는 할 수 없는 작업입니다."),
    HOST_NAME_TAKEN(HttpStatus.UNPROCESSABLE_CONTENT, "다른 호스트가 쓰고 있거나 심사 중인 활동명이에요. 다른 활동명을 입력해 주세요.",
            "다른 호스트가 쓰고 있거나 심사 중인 활동명입니다. 다른 활동명을 입력해 주십시오."),
    HOST_RESIGN_BLOCKED(HttpStatus.UNPROCESSABLE_CONTENT, "지금은 호스트를 그만둘 수 없어요.",
            "지금은 호스트를 그만둘 수 없습니다."),
    HOST_SUSPENDED(HttpStatus.UNPROCESSABLE_CONTENT, "활동이 정지되어 지금은 할 수 없어요.",
            "활동이 정지된 호스트는 할 수 없습니다."),
    PROGRAM_OPERATOR_HIDDEN(HttpStatus.UNPROCESSABLE_CONTENT, "운영자가 비공개한 프로그램이라 공개할 수 없어요.",
            "운영자가 비공개한 프로그램이라 공개할 수 없습니다."),
    PROGRAM_DELETE_BLOCKED(HttpStatus.UNPROCESSABLE_CONTENT, "지금은 프로그램을 삭제할 수 없어요.",
            "지금은 프로그램을 삭제할 수 없습니다."),
    SCHEDULE_PROGRAM_INCOMPLETE(HttpStatus.UNPROCESSABLE_CONTENT, "프로그램의 유형과 소요 시간을 먼저 저장해 주세요.",
            "프로그램의 유형과 소요 시간을 먼저 저장해 주십시오."),
    SCHEDULE_ALREADY_STARTED(HttpStatus.UNPROCESSABLE_CONTENT, "이미 시작된 일정이라 바꾸거나 취소할 수 없어요.",
            "이미 시작된 일정이라 바꾸거나 취소할 수 없습니다."),
    SCHEDULE_HAS_BOOKING(HttpStatus.UNPROCESSABLE_CONTENT, "예약을 받은 적이 있는 일정이라 삭제할 수 없어요.",
            "예약을 받은 적이 있는 일정이라 삭제할 수 없습니다."),
    /** 공개한 적이 있지만 지금은 볼 수 없는 프로그램 (007 research R5) */
    PROGRAM_UNAVAILABLE(HttpStatus.NOT_FOUND, "지금은 볼 수 없는 프로그램이에요.",
            "지금은 볼 수 없는 프로그램입니다."),
    CATEGORY_IN_USE(HttpStatus.UNPROCESSABLE_CONTENT, "프로그램이 쓰고 있는 카테고리라 삭제할 수 없어요.",
            "프로그램이 쓰고 있는 카테고리라 삭제할 수 없습니다."),
    BOOKING_OWN_PROGRAM(HttpStatus.UNPROCESSABLE_CONTENT, "내가 연 프로그램에는 예약할 수 없어요.",
            "자기 프로그램에는 예약할 수 없습니다."),
    BOOKING_DUPLICATED(HttpStatus.UNPROCESSABLE_CONTENT, "이 일정에 이미 예약이 있어요. 내 예약에서 확인해 주세요.",
            "이 일정에 이미 예약이 있습니다."),
    BOOKING_UNAVAILABLE(HttpStatus.UNPROCESSABLE_CONTENT, "지금은 예약을 받지 않는 일정이에요.",
            "지금은 예약을 받지 않는 일정입니다."),
    BOOKING_PRICE_CHANGED(HttpStatus.UNPROCESSABLE_CONTENT, "그사이 가격이 바뀌었어요. 금액을 확인하고 다시 신청해 주세요.",
            "그사이 가격이 바뀌었습니다. 금액을 확인하고 다시 신청해 주십시오."),
    BOOKING_PEOPLE_LIMIT_EXCEEDED(HttpStatus.UNPROCESSABLE_CONTENT, "한 번에 예약할 수 있는 인원을 넘었어요. 인원을 줄여 주세요.",
            "한 번에 예약할 수 있는 인원을 넘었습니다. 인원을 줄여 주십시오."),
    BOOKING_CAPACITY_EXCEEDED(HttpStatus.UNPROCESSABLE_CONTENT, "남은 자리가 모자라요. 인원이나 일정을 바꿔 주세요.",
            "남은 자리가 모자랍니다. 인원이나 일정을 바꿔 주십시오."),
    BOOKING_DEADLINE_PASSED(HttpStatus.UNPROCESSABLE_CONTENT, "기한이 지나 처리할 수 없어요.",
            "기한이 지나 처리할 수 없습니다."),
    ANNOUNCEMENT_SCHEDULE_CLOSED(HttpStatus.UNPROCESSABLE_CONTENT, "취소됐거나 끝난 일정이라 안내를 보낼 수 없어요.",
            "취소됐거나 끝난 일정이라 안내를 보낼 수 없습니다."),
    ANNOUNCEMENT_LIMIT_EXCEEDED(HttpStatus.UNPROCESSABLE_CONTENT, "오늘은 이 일정에 안내를 3번 보냈어요. 내일 다시 보낼 수 있어요.",
            "오늘은 이 일정에 안내를 3번 보냈습니다. 내일 다시 보낼 수 있습니다."),
    ANNOUNCEMENT_NO_RECIPIENT(HttpStatus.UNPROCESSABLE_CONTENT, "안내를 받을 손님이 없어요.",
            "안내를 받을 손님이 없습니다."),
    EXPORT_LIMIT_EXCEEDED(HttpStatus.UNPROCESSABLE_CONTENT, "한 번에 내려받을 수 있는 건수를 넘었어요. 조건을 좁혀 주세요.",
            "한 번에 내려받을 수 있는 건수를 넘었습니다. 조건을 좁혀 주십시오."),
    RECOMMENDATION_DUPLICATED(HttpStatus.UNPROCESSABLE_CONTENT, "이미 추천에 있는 프로그램이에요.",
            "이미 추천에 있는 프로그램입니다."),
    /** 일시 장애로 판단되면 상태만 503으로 바꿔 쓴다 */
    TEMPORARY_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "일시적인 오류가 생겼어요. 잠시 뒤 다시 시도해 주세요.",
            "일시적인 오류가 발생했습니다. 잠시 뒤 다시 시도해 주십시오.");

    private final HttpStatus status;
    private final String defaultMessage;
    private final String adminMessage;

    ErrorCode(HttpStatus status, String defaultMessage, String adminMessage) {
        this.status = status;
        this.defaultMessage = defaultMessage;
        this.adminMessage = adminMessage;
    }

    public HttpStatus status() {
        return status;
    }

    public String defaultMessage() {
        return defaultMessage;
    }

    /** 관리자 콘솔에 보일 문구. 관리자 콘솔은 합니다체를 쓴다 (002 research R11) */
    public String adminMessage() {
        return adminMessage;
    }
}
