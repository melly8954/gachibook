package com.gachibook.notification.inbox;

import com.gachibook.common.response.ApiResult;
import com.gachibook.common.security.AuthenticatedPrincipal;
import com.gachibook.notification.core.NotificationKind;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 손님의 푸시 설정 API (009 FR-005, C-17, notification-api 4장) */
@RestController
@RequestMapping("/api/me/notification-settings")
public class NotificationSettingController {

    /** 조회와 저장에 함께 쓴다 */
    public record MyNotificationSettings(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "회차 전날 안내의 푸시")
            @NotNull(message = "켤지 끌지 골라 주세요.") Boolean sessionReminderPush) {
    }

    private final NotificationSettingService settings;

    public NotificationSettingController(NotificationSettingService settings) {
        this.settings = settings;
    }

    /** 푸시 설정 조회 */
    @GetMapping
    ApiResult<MyNotificationSettings> getMyNotificationSettings(
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(new MyNotificationSettings(
                settings.isPushOn(principal.id(), NotificationKind.SESSION_REMINDER)));
    }

    /** 푸시 설정 저장 */
    @PutMapping
    ApiResult<MyNotificationSettings> updateMyNotificationSettings(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody MyNotificationSettings form) {
        settings.changeSessionReminderPush(principal.id(), form.sessionReminderPush());
        return ApiResult.ok(form);
    }
}
