package com.gachibook.common.paging;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** 이어 불러오는 손님 목록 응답 (001 api-common 3장) */
public record CursorResponse<T>(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<T> items,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}, description = "null이면 더 없음")
        String nextCursor,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"integer", "null"}, format = "int64",
                description = "첫 응답에만 값이 있고 다음 응답에서는 null")
        Long totalElements) {

    /** 커서 없이 부른 첫 응답 */
    public static <T> CursorResponse<T> first(List<T> items, String nextCursor, long totalElements) {
        return new CursorResponse<>(items, nextCursor, totalElements);
    }

    /** 이어서 부른 응답. 전체 수를 다시 세지 않는다 */
    public static <T> CursorResponse<T> next(List<T> items, String nextCursor) {
        return new CursorResponse<>(items, nextCursor, null);
    }
}
