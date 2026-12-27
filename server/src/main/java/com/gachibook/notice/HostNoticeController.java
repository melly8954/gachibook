package com.gachibook.notice;

import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.common.response.ApiResult;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 호스트 센터의 공지 API. 전체 공지와 호스트 대상 공지를 함께 본다 (010 H-10, home-api 2장) */
@RestController
@RequestMapping("/api/host/notices")
public class HostNoticeController {

    private final NoticeQuery query;

    public HostNoticeController(NoticeQuery query) {
        this.query = query;
    }

    /** 게시 중인 공지 목록 조회 */
    @GetMapping
    ApiResult<PageResponse<HostNoticeItem>> getHostNotices(
            @Parameter(description = "제목에서 찾을 단어. 100자까지") @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
        return ApiResult.ok(query.findForHost(keyword, new PageQuery(page, size, null)));
    }

    /** 공지 하나 조회 */
    @GetMapping("/{id}")
    ApiResult<HostNotice> getHostNotice(@PathVariable long id) {
        return ApiResult.ok(query.getForHost(id));
    }
}
