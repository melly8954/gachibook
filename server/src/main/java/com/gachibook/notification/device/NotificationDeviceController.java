package com.gachibook.notification.device;

import com.gachibook.common.push.PushProperties;
import com.gachibook.common.response.ApiResult;
import com.gachibook.member.auth.MemberPrincipalResolver;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 손님의 알림 받을 기기 API (009 FR-008, notification-api 3장) */
@RestController
@RequestMapping("/api")
public class NotificationDeviceController {

    public record AppDeviceForm(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Expo 푸시 토큰") String token) {

        // 토큰이 로그에 남지 않게 함
        @Override
        public String toString() {
            return "AppDeviceForm[가림]";
        }
    }

    public record WebPushKey(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                    description = "브라우저가 구독할 때 쓰는 키. null이면 브라우저 알림을 쓸 수 없는 환경이다") String publicKey) {
    }

    private final NotificationDeviceService devices;
    private final PushProperties properties;

    public NotificationDeviceController(NotificationDeviceService devices, PushProperties properties) {
        this.devices = devices;
        this.properties = properties;
    }

    /** 브라우저 알림의 공개 키 조회 */
    @GetMapping("/web-push/public-key")
    ApiResult<WebPushKey> getWebPushPublicKey() {
        return ApiResult.ok(new WebPushKey(properties.web().publicKeyOrNull()));
    }

    /** 앱 등록 */
    @PutMapping("/notification-devices/app")
    ApiResult<Void> registerAppDevice(@RequestBody AppDeviceForm form, HttpServletRequest request) {
        devices.registerApp(MemberPrincipalResolver.currentSessionId(request), form.token());
        return ApiResult.ok();
    }

    /** 손님 웹의 브라우저 등록 */
    @PutMapping("/notification-devices/browser")
    ApiResult<Void> registerBrowserDevice(@RequestBody BrowserSubscriptionForm form, HttpServletRequest request) {
        devices.registerBrowser(MemberPrincipalResolver.currentSessionId(request), DeviceChannel.CUSTOMER_WEB, form);
        return ApiResult.ok();
    }
}
