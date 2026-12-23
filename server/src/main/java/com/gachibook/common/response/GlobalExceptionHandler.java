package com.gachibook.common.response;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** 컨트롤러 예외의 공통 처리기 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler
    ResponseEntity<ApiResult<Void>> handle(Exception e) throws Exception {
        // 권한 예외는 Spring Security의 인증 진입점과 거부 처리기가 응답
        if (e instanceof AccessDeniedException || e instanceof AuthenticationException) {
            throw e;
        }
        return ApiErrorResponses.of(e);
    }
}
