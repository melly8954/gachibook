package com.gachibook.audit.check;

import com.gachibook.common.response.ApiResult;
import com.gachibook.common.security.AuthenticatedPrincipal;
import com.gachibook.common.security.SuperAdminOnly;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 운영 기록의 점검 API (012 A-26, FR-011, audit-api 5장) */
@RestController
@RequestMapping("/api/admin/audit-checks")
@SuperAdminOnly
public class AuditCheckController {

    private final AuditCheckService service;

    public AuditCheckController(AuditCheckService service) {
        this.service = service;
    }

    /** 달마다의 점검 상태 조회 */
    @GetMapping
    ApiResult<AuditCheckMonths> getAuditChecks() {
        return ApiResult.ok(service.getMonths());
    }

    /** 점검 완료 표시 */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ApiResult<Void> createAuditCheck(@Valid @RequestBody AuditCheckForm form,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        service.check(form, principal.id());
        return ApiResult.ok();
    }
}
