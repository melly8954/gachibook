package com.gachibook.audit.admin;

import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.common.response.ApiResult;
import com.gachibook.common.security.AuthenticatedPrincipal;
import com.gachibook.common.security.SuperAdminOnly;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 접근 기록 조회 API. 고치거나 지우는 API는 두지 않는다 (012 A-26, FR-007, audit-api 2장) */
@RestController
@RequestMapping("/api/admin/access-logs")
@SuperAdminOnly
public class AccessLogController {

    private final AuditViewService service;

    public AccessLogController(AuditViewService service) {
        this.service = service;
    }

    /** 접근 기록 목록 조회 */
    @GetMapping
    ApiResult<PageResponse<AccessLogItem>> getAccessLogs(@ParameterObject AccessLogQuery.Condition condition,
            @ParameterObject PageQuery page, @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.findAccesses(condition, page, principal.id()));
    }
}
