package com.gachibook.common.response;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;

/** 컨트롤러 예외의 공통 처리기 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler
    ResponseEntity<ApiResult<Void>> handle(Exception e, HttpServletRequest request) throws Exception {
        // 권한 예외는 Spring Security의 인증 진입점과 거부 처리기가 응답
        if (e instanceof AccessDeniedException || e instanceof AuthenticationException) {
            throw e;
        }
        // 실시간 연결을 화면이 먼저 끊은 것이라 답할 곳도, 오류로 남길 일도 없음 (009 FR-006)
        if (e instanceof AsyncRequestNotUsableException) {
            return null;
        }
        return ApiErrorResponses.forRequest(request).of(e);
    }
}
