package com.gachibook.notification.device;

import com.gachibook.common.response.ApiResult;
import com.gachibook.member.auth.MemberPrincipalResolver;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 호스트 센터의 알림 받을 기기 API (009 FR-008, notification-api 3장) */
@RestController
@RequestMapping("/api/host/notification-devices")
public class HostNotificationDeviceController {

    private final NotificationDeviceService devices;

    public HostNotificationDeviceController(NotificationDeviceService devices) {
        this.devices = devices;
    }

    /** 호스트 센터의 브라우저 등록 */
    @PutMapping("/browser")
    ApiResult<Void> registerHostBrowserDevice(@RequestBody BrowserSubscriptionForm form, HttpServletRequest request) {
        devices.registerBrowser(MemberPrincipalResolver.currentSessionId(request), DeviceChannel.HOST_WEB, form);
        return ApiResult.ok();
    }
}
