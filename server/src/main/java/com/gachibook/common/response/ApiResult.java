package com.gachibook.common.response;

import io.swagger.v3.oas.annotations.media.Schema;

/** API 공통 응답 래퍼 (001 api-common 2장) */
public record ApiResult<T>(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean success,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) T data,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ApiError error) {

    /** 성공 응답 생성 */
    public static <T> ApiResult<T> ok(T data) {
        return new ApiResult<>(true, data, null);
    }

    /** 내용 없는 성공 응답 생성 */
    public static ApiResult<Void> ok() {
        return new ApiResult<>(true, null, null);
    }

    /** 실패 응답 생성 */
    public static ApiResult<Void> fail(ApiError error) {
        return new ApiResult<>(false, null, error);
    }
}
