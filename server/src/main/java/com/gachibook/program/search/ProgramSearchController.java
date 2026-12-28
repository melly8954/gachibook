package com.gachibook.program.search;

import com.gachibook.common.paging.CursorResponse;
import com.gachibook.common.response.ApiResult;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 손님의 프로그램 탐색 API. 로그인 없이 쓴다 (007 program-search-api) */
@RestController
public class ProgramSearchController {

    private final ProgramSearchService search;
    private final ProgramViewService views;
    private final ProgramRegions regions;
    private final ProgramHosts hosts;

    public ProgramSearchController(ProgramSearchService search, ProgramViewService views, ProgramRegions regions,
            ProgramHosts hosts) {
        this.search = search;
        this.views = views;
        this.regions = regions;
        this.hosts = hosts;
    }

    /** 조건에 맞는 프로그램 목록 조회 */
    @GetMapping("/api/programs")
    ApiResult<CursorResponse<ProgramCard>> searchPrograms(@ParameterObject ProgramSearchRequest request) {
        return ApiResult.ok(search.search(request));
    }

    /** 프로그램 상세 조회 */
    @GetMapping("/api/programs/{id}")
    ApiResult<ProgramView> getProgram(@PathVariable long id) {
        return ApiResult.ok(views.get(id));
    }

    /** 고를 수 있는 지역 조회 */
    @GetMapping("/api/program-regions")
    ApiResult<ProgramRegionList> getProgramRegions() {
        return ApiResult.ok(regions.getAll());
    }

    /** 조건으로 걸 수 있는 호스트 조회 */
    @GetMapping("/api/program-hosts")
    ApiResult<ProgramHostList> getProgramHosts(@RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long id) {
        return ApiResult.ok(hosts.find(keyword, id));
    }
}
