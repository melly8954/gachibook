package com.gachibook.audit.admin;

import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.common.response.ApiResult;
import com.gachibook.common.security.AuthenticatedPrincipal;
import com.gachibook.common.security.SuperAdminOnly;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 작업 기록 조회 API. 고치거나 지우는 API는 두지 않는다 (012 A-26, FR-007, audit-api 1장) */
@RestController
@RequestMapping("/api/admin/audit-logs")
@SuperAdminOnly
public class AuditLogController {

    private final AuditViewService service;
    private final AuditLogQuery query;

    public AuditLogController(AuditViewService service, AuditLogQuery query) {
        this.service = service;
        this.query = query;
    }

    /** 작업 기록 목록 조회 */
    @GetMapping
    ApiResult<PageResponse<AuditLogItem>> getAuditLogs(@ParameterObject AuditLogQuery.Condition condition,
            @ParameterObject PageQuery page, @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.findActions(condition, page, principal.id()));
    }

    /** 기록 하나의 전후 값 조회 */
    @GetMapping("/{id}/changes")
    ApiResult<AuditLogChanges> getAuditLogChanges(@PathVariable long id) {
        return ApiResult.ok(query.getChanges(id));
    }

    /** 목록의 조건에서 고를 값 조회 */
    @GetMapping("/filter-options")
    ApiResult<AuditFilterOptions> getAuditFilterOptions() {
        return ApiResult.ok(query.getFilterOptions());
    }
}
