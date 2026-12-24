package com.gachibook.common.login;

import com.gachibook.common.response.ApiError;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * 로그인이나 비밀번호 확인을 거절하는 예외
 *
 * <p>거절해도 연속 실패 횟수는 저장되어야 하므로, 이 예외를 던지는 트랜잭션은 {@code noRollbackFor}로 지정한다(002 research R6).
 */
public class LoginRejectedException extends BusinessException {

    /** 다시 시도할 수 있을 때까지 남은 시간 */
    public record RetryAfter(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long retryAfterSeconds) {
    }

    public LoginRejectedException(ErrorCode code) {
        this(code, null, null);
    }

    private LoginRejectedException(ErrorCode code, Object details, List<ApiError.FieldError> fieldErrors) {
        super(code, null, details, fieldErrors);
    }

    static LoginRejectedException blocked(long retryAfterSeconds) {
        return new LoginRejectedException(ErrorCode.LOGIN_BLOCKED, new RetryAfter(retryAfterSeconds), null);
    }

    /** 틀린 현재 비밀번호처럼 입력 칸에 알릴 거절 */
    public static LoginRejectedException invalidField(String field, String message) {
        return new LoginRejectedException(ErrorCode.VALIDATION_FAILED, null,
                List.of(new ApiError.FieldError(field, message)));
    }
}
