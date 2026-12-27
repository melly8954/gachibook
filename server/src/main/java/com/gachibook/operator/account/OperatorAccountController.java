package com.gachibook.operator.account;

import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.common.response.ApiResult;
import com.gachibook.common.security.AuthenticatedPrincipal;
import com.gachibook.common.security.SuperAdminOnly;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 운영자 계정 관리 API (002 A-23, A-24, operator-api 3장) */
@RestController
@RequestMapping("/api/admin/operators")
@SuperAdminOnly
public class OperatorAccountController {

    private final OperatorAccountService service;
    private final OperatorAccountQuery query;

    public OperatorAccountController(OperatorAccountService service, OperatorAccountQuery query) {
        this.service = service;
        this.query = query;
    }

    /** 목록 조회 */
    @GetMapping
    ApiResult<PageResponse<OperatorSummary>> getOperators(@ParameterObject OperatorAccountQuery.Condition condition,
            @ParameterObject PageQuery page) {
        return ApiResult.ok(query.find(condition, page));
    }

    /** 만들기 */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ApiResult<TempPassword> createOperator(@Valid @RequestBody OperatorCreateForm form,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.create(form, principal.id()));
    }

    /** 상세 조회 */
    @GetMapping("/{id}")
    ApiResult<OperatorDetail> getOperator(@PathVariable long id,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.get(id, principal.id()));
    }

    /** 이름과 역할 수정 */
    @PutMapping("/{id}")
    ApiResult<OperatorDetail> updateOperator(@PathVariable long id, @Valid @RequestBody OperatorUpdateForm form,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.update(id, form, principal.id()));
    }

    /** 비밀번호 초기화 */
    @PostMapping("/{id}/password-reset")
    ApiResult<TempPassword> resetOperatorPassword(@PathVariable long id,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.resetPassword(id, principal.id()));
    }

    /** OTP 등록 초기화 */
    @PostMapping("/{id}/otp-reset")
    ApiResult<OperatorDetail> resetOperatorOtp(@PathVariable long id,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.resetOtp(id, principal.id()));
    }

    /** 비활성화 */
    @PostMapping("/{id}/deactivate")
    ApiResult<OperatorDetail> deactivateOperator(@PathVariable long id,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.deactivate(id, principal.id()));
    }

    /** 재활성화 */
    @PostMapping("/{id}/activate")
    ApiResult<OperatorDetail> activateOperator(@PathVariable long id,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.activate(id, principal.id()));
    }
}
