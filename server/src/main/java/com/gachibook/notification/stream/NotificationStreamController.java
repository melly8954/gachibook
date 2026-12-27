package com.gachibook.notification.stream;

import com.gachibook.common.security.AuthenticatedPrincipal;
import com.gachibook.member.auth.MemberPrincipalResolver;
import com.gachibook.notification.core.Inbox;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * 새 알림을 바로 보내는 연결 API (009 FR-006, notification-api 2장). 공통 래퍼를 쓰지 않는다
 *
 * <p>경로는 {@link MemberPrincipalResolver}가 로그인을 연장하지 않는 요청으로 구분한다.
 */
@RestController
public class NotificationStreamController {

    // no-transform이 없으면 웹 서버가 압축하려고 모아 두어 바로 가지 않음 (009 research R9)
    private static final String NO_BUFFERING = "no-cache, no-transform";

    private final NotificationStreams streams;

    public NotificationStreamController(NotificationStreams streams) {
        this.streams = streams;
    }

    /** 손님 알림함의 실시간 연결 */
    @GetMapping(path = MemberPrincipalResolver.CUSTOMER_STREAM, produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @ApiResponse(responseCode = "200", description = "connected, notification, closed 이벤트",
            content = @Content(mediaType = MediaType.TEXT_EVENT_STREAM_VALUE, schema = @Schema(type = "string")))
    ResponseEntity<SseEmitter> streamNotifications(@AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest request) {
        return open(principal, request, Inbox.CUSTOMER);
    }

    /** 호스트 알림함의 실시간 연결 */
    @GetMapping(path = MemberPrincipalResolver.HOST_STREAM, produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @ApiResponse(responseCode = "200", description = "connected, notification, closed 이벤트",
            content = @Content(mediaType = MediaType.TEXT_EVENT_STREAM_VALUE, schema = @Schema(type = "string")))
    ResponseEntity<SseEmitter> streamHostNotifications(@AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest request) {
        return open(principal, request, Inbox.HOST);
    }

    private ResponseEntity<SseEmitter> open(AuthenticatedPrincipal principal, HttpServletRequest request,
            Inbox inbox) {
        return ResponseEntity.ok().contentType(MediaType.TEXT_EVENT_STREAM)
                .header(HttpHeaders.CACHE_CONTROL, NO_BUFFERING)
                .body(streams.open(principal.id(), MemberPrincipalResolver.currentSessionId(request), inbox));
    }
}
