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

/** 호스트의 푸시 설정 API (009 FR-005, H-09, notification-api 4장) */
@RestController
@RequestMapping("/api/host/notification-settings")
public class HostNotificationSettingController {

    /** 조회와 저장에 함께 쓴다 */
    public record HostNotificationSettings(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "처리 기한 임박의 푸시")
            @NotNull(message = "켤지 끌지 골라 주세요.") Boolean dueSoonPush) {
    }

    private final NotificationSettingService settings;

    public HostNotificationSettingController(NotificationSettingService settings) {
        this.settings = settings;
    }

    /** 푸시 설정 조회 */
    @GetMapping
    ApiResult<HostNotificationSettings> getHostNotificationSettings(
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(new HostNotificationSettings(
                settings.isPushOn(principal.id(), NotificationKind.BOOKING_DUE_SOON)));
    }

    /** 푸시 설정 저장 */
    @PutMapping
    ApiResult<HostNotificationSettings> updateHostNotificationSettings(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody HostNotificationSettings form) {
        settings.changeDueSoonPush(principal.id(), form.dueSoonPush());
        return ApiResult.ok(form);
    }
}
