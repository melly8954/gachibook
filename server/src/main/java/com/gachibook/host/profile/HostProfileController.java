package com.gachibook.host.profile;

import com.gachibook.common.response.ApiResult;
import com.gachibook.common.security.AuthenticatedPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 호스트의 프로필 API (005 H-09, host-api 2장) */
@RestController
@RequestMapping("/api/host/profile")
public class HostProfileController {

    private final HostProfileService service;

    public HostProfileController(HostProfileService service) {
        this.service = service;
    }

    /** 프로필 조회 */
    @GetMapping
    ApiResult<HostProfileView> getHostProfile(@AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.get(principal.id()));
    }

    /** 프로필 수정 */
    @PutMapping
    ApiResult<HostProfileView> updateHostProfile(@AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody HostProfileForm form) {
        return ApiResult.ok(service.update(principal.id(), form));
    }
}
