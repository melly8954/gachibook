package com.gachibook.common.response;

import com.gachibook.common.address.AddressSearchException;
import com.gachibook.common.mail.MailSendException;
import jakarta.persistence.OptimisticLockException;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.TypeMismatchException;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.validation.BindException;
import org.springframework.validation.BindingResult;
import org.springframework.validation.Errors;
import org.springframework.validation.ObjectError;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.web.ErrorResponse;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;

/**
 * 예외를 공통 오류 응답으로 바꾸는 곳
 *
 * <p>컨트롤러 예외와 필터 단계 예외가 같은 규칙을 쓰게 한곳에 둔다(001 api-common 2장 "래퍼를 내는 지점").
 */
final class ApiErrorResponses {

    private static final Logger log = LoggerFactory.getLogger(ApiErrorResponses.class);

    private final boolean admin;

    private ApiErrorResponses(boolean admin) {
        this.admin = admin;
    }

    /** 요청한 영역의 말투로 응답을 만드는 도구. 관리자 콘솔만 합니다체다 (002 research R11) */
    static ApiErrorResponses forRequest(HttpServletRequest request) {
        // /error로 넘어온 요청은 원래 경로를 속성에서 읽어야 함
        Object original = request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI);
        String path = original == null ? request.getRequestURI() : original.toString();
        return new ApiErrorResponses(path.startsWith("/api/admin/"));
    }

    private String message(ErrorCode code) {
        return admin ? code.adminMessage() : code.defaultMessage();
    }

    ResponseEntity<ApiResult<Void>> of(Throwable e) {
        return switch (e) {
            case BusinessException b -> build(b.code(), b.code().status(),
                    b.customMessage() == null ? message(b.code()) : b.customMessage(), b.fieldErrors(), b.details());
            case BindException b -> ofBinding(b);
            case HandlerMethodValidationException h -> validationFailed(fieldErrors(h));
            case ConstraintViolationException c -> validationFailed(c.getConstraintViolations().stream()
                    .map(v -> new ApiError.FieldError(v.getPropertyPath().toString(), v.getMessage())).toList());
            case MaxUploadSizeExceededException m -> of(ErrorCode.IMAGE_TOO_LARGE);
            case MultipartException m -> isSizeExceeded(m) ? of(ErrorCode.IMAGE_TOO_LARGE) : of(ErrorCode.BAD_REQUEST);
            case HttpMessageNotReadableException h -> of(ErrorCode.BAD_REQUEST);
            case TypeMismatchException t -> of(ErrorCode.BAD_REQUEST);
            case ErrorResponse r -> ofStatus(r.getStatusCode(), r.getHeaders(), e);
            case MailSendException m -> unavailable(e);
            case AddressSearchException a -> unavailable(e);
            case CannotCreateTransactionException c -> unavailable(e);
            case DataAccessResourceFailureException d -> unavailable(e);
            // 버전 비교를 통과한 뒤 저장이 겹친 경우 (001 FR-022). 일시 장애의 하위 예외라 먼저 판단해야 함
            case OptimisticLockingFailureException o -> of(ErrorCode.CONFLICT_MODIFIED);
            case OptimisticLockException o -> of(ErrorCode.CONFLICT_MODIFIED);
            case TransientDataAccessException t -> unavailable(e);
            default -> isSizeExceeded(e) ? of(ErrorCode.IMAGE_TOO_LARGE) : unexpected(e);
        };
    }

    ResponseEntity<ApiResult<Void>> of(ErrorCode code) {
        return build(code, code.status(), message(code), null, null);
    }

    /** 예외 없이 상태 코드만 있을 때의 응답. 원래 상태를 지킨다 */
    ResponseEntity<ApiResult<Void>> ofStatus(HttpStatusCode status, HttpHeaders headers, Throwable cause) {
        if (status.is5xxServerError()) {
            log.error("처리하지 못한 오류 {}", status.value(), cause);
        }
        ErrorCode code = codeOf(status);
        return ResponseEntity.status(status)
                .headers(headers)
                .contentType(MediaType.APPLICATION_JSON)
                .body(ApiResult.fail(error(code, message(code), null, null)));
    }

    private static ErrorCode codeOf(HttpStatusCode status) {
        return switch (status.value()) {
            case 401 -> ErrorCode.UNAUTHENTICATED;
            case 403 -> ErrorCode.FORBIDDEN;
            case 404 -> ErrorCode.NOT_FOUND;
            case 405 -> ErrorCode.METHOD_NOT_ALLOWED;
            case 413 -> ErrorCode.IMAGE_TOO_LARGE;
            case 415 -> ErrorCode.UNSUPPORTED_MEDIA_TYPE;
            default -> status.is4xxClientError() ? ErrorCode.BAD_REQUEST : ErrorCode.TEMPORARY_ERROR;
        };
    }

    private ResponseEntity<ApiResult<Void>> ofBinding(BindingResult result) {
        // 쿼리 값의 타입이 맞지 않은 것은 입력 검사 실패가 아니라 BAD_REQUEST (api-common 2장)
        if (result.getFieldErrors().stream().anyMatch(org.springframework.validation.FieldError::isBindingFailure)) {
            return of(ErrorCode.BAD_REQUEST);
        }
        return validationFailed(fieldErrors(result));
    }

    private static List<ApiError.FieldError> fieldErrors(HandlerMethodValidationException e) {
        List<ApiError.FieldError> errors = new ArrayList<>();
        e.getParameterValidationResults().forEach(result -> {
            if (result instanceof ParameterErrors parameterErrors) {
                errors.addAll(fieldErrors(parameterErrors));
                return;
            }
            String name = result.getMethodParameter().getParameterName();
            for (MessageSourceResolvable error : result.getResolvableErrors()) {
                errors.add(new ApiError.FieldError(name == null ? "" : name, error.getDefaultMessage()));
            }
        });
        return errors;
    }

    private static List<ApiError.FieldError> fieldErrors(Errors errors) {
        return errors.getAllErrors().stream().map(ApiErrorResponses::fieldError).toList();
    }

    private static ApiError.FieldError fieldError(ObjectError error) {
        String field = error instanceof org.springframework.validation.FieldError f ? f.getField() : "";
        return new ApiError.FieldError(field, error.getDefaultMessage());
    }

    private ResponseEntity<ApiResult<Void>> validationFailed(List<ApiError.FieldError> errors) {
        ErrorCode code = ErrorCode.VALIDATION_FAILED;
        return build(code, code.status(), message(code), errors, null);
    }

    private ResponseEntity<ApiResult<Void>> unavailable(Throwable e) {
        log.error("일시 장애", e);
        ErrorCode code = ErrorCode.TEMPORARY_ERROR;
        return build(code, HttpStatus.SERVICE_UNAVAILABLE, message(code), null, null);
    }

    private ResponseEntity<ApiResult<Void>> unexpected(Throwable e) {
        log.error("처리하지 못한 예외", e);
        return of(ErrorCode.TEMPORARY_ERROR);
    }

    // 필터 단계에서는 Spring 예외로 바뀌기 전의 Tomcat 예외가 그대로 나온다
    private static boolean isSizeExceeded(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof MaxUploadSizeExceededException || t.getClass().getSimpleName().endsWith("SizeLimitExceededException")) {
                return true;
            }
        }
        return false;
    }

    private static ResponseEntity<ApiResult<Void>> build(ErrorCode code, HttpStatusCode status, String message,
            List<ApiError.FieldError> fieldErrors, Object details) {
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_JSON)
                .body(ApiResult.fail(error(code, message, fieldErrors, details)));
    }

    private static ApiError error(ErrorCode code, String message, List<ApiError.FieldError> fieldErrors, Object details) {
        return new ApiError(code, message, fieldErrors, details, MDC.get(TraceIdFilter.KEY));
    }
}
