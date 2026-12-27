package com.gachibook.home.recommend;

import com.gachibook.common.response.ApiResult;
import com.gachibook.common.security.CmsOnly;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 배너와 추천에 고를 프로그램 API (010 A-16, A-17, home-api 3장) */
@RestController
@RequestMapping("/api/admin/program-options")
@CmsOnly
public class AdminProgramOptionController {

    private final ProgramOptionQuery query;

    public AdminProgramOptionController(ProgramOptionQuery query) {
        this.query = query;
    }

    /** 제목이나 활동명으로 찾기 */
    @GetMapping
    ApiResult<ProgramOptionList> getProgramOptions(@RequestParam(required = false) String keyword) {
        return ApiResult.ok(query.find(keyword));
    }
}
