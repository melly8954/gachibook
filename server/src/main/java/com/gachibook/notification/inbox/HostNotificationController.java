package com.gachibook.notification.inbox;

import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.common.response.ApiResult;
import com.gachibook.common.security.AuthenticatedPrincipal;
import com.gachibook.notification.core.Inbox;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 호스트 센터의 알림함 API (009 H-11, notification-api 1장) */
@RestController
@RequestMapping("/api/host/notifications")
public class HostNotificationController {

    private final NotificationInbox inbox;

    public HostNotificationController(NotificationInbox inbox) {
        this.inbox = inbox;
    }

    /** 알림 목록 조회. 최신순이다 */
    @GetMapping
    ApiResult<PageResponse<NotificationItem>> getHostNotifications(
            @AuthenticationPrincipal AuthenticatedPrincipal principal, @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return ApiResult.ok(inbox.findForHost(principal.id(), new PageQuery(page, size, null)));
    }

    /** 안 읽은 수 조회 */
    @GetMapping("/unread-count")
    ApiResult<UnreadCount> getUnreadHostNotificationCount(
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(new UnreadCount(inbox.countUnread(principal.id(), Inbox.HOST)));
    }

    /** 읽음 표시 */
    @PostMapping("/{id}/read")
    ApiResult<UnreadCount> readHostNotification(@AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable long id) {
        return ApiResult.ok(new UnreadCount(inbox.read(principal.id(), Inbox.HOST, id)));
    }

    /** 모두 읽음 */
    @PostMapping("/read-all")
    ApiResult<UnreadCount> readAllHostNotifications(@AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody ReadAllForm form) {
        return ApiResult.ok(new UnreadCount(inbox.readAll(principal.id(), Inbox.HOST, form.lastId())));
    }
}
