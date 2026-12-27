package com.gachibook.notice;

import com.gachibook.common.paging.CursorResponse;
import com.gachibook.common.response.ApiResult;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 손님의 공지 API. 로그인 없이 연다 (010 C-12, C-13, home-api 1장) */
@RestController
@RequestMapping("/api/notices")
public class NoticeController {

    private final NoticeQuery query;

    public NoticeController(NoticeQuery query) {
        this.query = query;
    }

    /** 게시 중인 전체 공지 목록 조회 */
    @GetMapping
    ApiResult<CursorResponse<PublicNoticeItem>> getNotices(
            @Parameter(description = "제목에서 찾을 단어. 100자까지") @RequestParam(required = false) String keyword,
            @Parameter(description = "앞 응답의 nextCursor") @RequestParam(required = false) String cursor) {
        return ApiResult.ok(query.findForGuest(keyword, cursor));
    }

    /** 공지 하나 조회 */
    @GetMapping("/{id}")
    ApiResult<PublicNotice> getNotice(@PathVariable long id) {
        return ApiResult.ok(query.getForGuest(id));
    }
}
