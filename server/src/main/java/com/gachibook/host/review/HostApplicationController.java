package com.gachibook.host.review;

import com.gachibook.common.response.ApiResult;
import com.gachibook.common.security.AuthenticatedPrincipal;
import com.gachibook.host.profile.HostInfoForm;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 회원의 입점 신청 API (005 C-14, host-api 1장) */
@RestController
@RequestMapping("/api/me/host-application")
public class HostApplicationController {

    private final HostApplicationService service;

    public HostApplicationController(HostApplicationService service) {
        this.service = service;
    }

    /** 입점 상태 조회 */
    @GetMapping
    ApiResult<HostApplicationView> getHostApplication(@AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.get(principal.id()));
    }

    /** 입점 신청. 반려되거나 그만둔 뒤에도 다시 신청할 수 있다 */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ApiResult<HostApplicationView> applyForHost(@AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody HostInfoForm form) {
        return ApiResult.ok(service.apply(principal.id(), form.toInfo()));
    }
}
