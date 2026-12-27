package com.gachibook.notification.announcement;

import com.gachibook.common.response.ApiResult;
import com.gachibook.common.security.AuthenticatedPrincipal;
import com.gachibook.host.profile.TextLength;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 호스트의 일정 안내 API (009 FR-007, notification-api 5장) */
@RestController
@RequestMapping("/api/host/programs/{programId}/schedules/{id}/announcements")
public class HostAnnouncementController {

    public record AnnouncementForm(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "예약한 손님에게 그대로 보인다")
            @TextLength(max = ScheduleAnnouncement.CONTENT_MAX_LENGTH, message = "안내 글은 1~500자로 입력해 주세요.")
            String content) {
    }

    private final ScheduleAnnouncementService service;

    public HostAnnouncementController(ScheduleAnnouncementService service) {
        this.service = service;
    }

    /** 보낸 안내 조회 */
    @GetMapping
    ApiResult<ScheduleAnnouncements> getAnnouncements(@AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable long programId, @PathVariable long id) {
        return ApiResult.ok(service.find(principal.id(), programId, id));
    }

    /** 안내 보내기 */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ApiResult<ScheduleAnnouncements> sendAnnouncement(@AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable long programId, @PathVariable long id, @Valid @RequestBody AnnouncementForm form) {
        return ApiResult.ok(service.send(principal.id(), programId, id, form.content()));
    }
}
