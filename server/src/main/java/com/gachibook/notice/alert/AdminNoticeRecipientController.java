package com.gachibook.notice.alert;

import com.gachibook.common.response.ApiResult;
import com.gachibook.common.security.CmsOnly;
import com.gachibook.notice.NoticeAudience;
import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 운영 안내 알림을 받을 인원 API (010 A-19, home-api 3장) */
@RestController
@RequestMapping("/api/admin/notices/recipient-count")
@CmsOnly
public class AdminNoticeRecipientController {

    public record NoticeRecipientCount(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long count) {
    }

    private final NoticeRecipients recipients;

    public AdminNoticeRecipientController(NoticeRecipients recipients) {
        this.recipients = recipients;
    }

    /** 지금 보내면 알림을 받을 회원의 수 조회 */
    @GetMapping
    ApiResult<NoticeRecipientCount> getNoticeRecipientCount(@RequestParam NoticeAudience audience) {
        return ApiResult.ok(new NoticeRecipientCount(recipients.count(audience)));
    }
}
