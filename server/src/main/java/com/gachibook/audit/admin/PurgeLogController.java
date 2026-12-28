package com.gachibook.audit.admin;

import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.common.response.ApiResult;
import com.gachibook.common.security.SuperAdminOnly;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 파기 기록 조회 API. 고치거나 지우는 API는 두지 않는다 (012 A-26, FR-007, audit-api 3장) */
@RestController
@RequestMapping("/api/admin/purge-logs")
@SuperAdminOnly
public class PurgeLogController {

    private final PurgeLogQuery query;

    public PurgeLogController(PurgeLogQuery query) {
        this.query = query;
    }

    /** 파기 기록 목록 조회 */
    @GetMapping
    ApiResult<PageResponse<PurgeLogItem>> getPurgeLogs(@ParameterObject PurgeLogQuery.Condition condition,
            @ParameterObject PageQuery page) {
        return ApiResult.ok(query.find(condition, page));
    }
}
