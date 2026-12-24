package com.gachibook.common.response;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 필터 단계 예외와 /error 경로의 공통 처리기 */
@Hidden
@RestController
public class ApiErrorController implements ErrorController {

    @RequestMapping("${spring.web.error.path:${error.path:/error}}")
    ResponseEntity<ApiResult<Void>> handle(HttpServletRequest request) {
        Throwable cause = (Throwable) request.getAttribute(RequestDispatcher.ERROR_EXCEPTION);
        while (cause instanceof ServletException && cause.getCause() != null) {
            cause = cause.getCause();
        }
        if (cause != null) {
            return ApiErrorResponses.forRequest(request).of(cause);
        }
        Integer status = (Integer) request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        // 오류 없이 /error를 직접 연 요청은 없는 경로로 처리
        return ApiErrorResponses.forRequest(request)
                .ofStatus(HttpStatusCode.valueOf(status == null ? 404 : status), HttpHeaders.EMPTY, null);
    }
}
