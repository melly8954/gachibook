package com.gachibook.notification.device;

import com.gachibook.common.response.ApiError;
import com.gachibook.common.response.BusinessException;
import com.gachibook.member.auth.MemberSessionService;
import com.gachibook.member.auth.SessionKind;
import com.zerodeplibs.webpush.key.PublicKeySources;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 지금 로그인에 알림 받을 기기 등록 (009 FR-008, research R5). 지우는 일은 로그인 기록이 지워질 때 함께 된다 */
@Service
@Transactional
public class NotificationDeviceService {

    private static final Pattern EXPO_TOKEN = Pattern.compile("ExponentPushToken\\[[\\w-]{1,100}]");
    // RFC 8291 3.2절
    private static final int AUTH_BYTES = 16;

    private final NotificationDeviceRepository devices;
    private final MemberSessionService sessions;
    private final PushEndpointRule endpoints;
    private final Clock clock;

    public NotificationDeviceService(NotificationDeviceRepository devices, MemberSessionService sessions,
            PushEndpointRule endpoints, Clock clock) {
        this.devices = devices;
        this.sessions = sessions;
        this.endpoints = endpoints;
        this.clock = clock;
    }

    /** 앱 등록. 앱 로그인이 아니거나 Expo의 토큰이 아니면 거절한다 */
    public void registerApp(UUID sessionId, String token) {
        if (token == null || !EXPO_TOKEN.matcher(token).matches()) {
            throw BusinessException.invalidFields(List.of(new ApiError.FieldError("token", "푸시 토큰이 올바르지 않아요.")));
        }
        if (sessions.lock(sessionId) != SessionKind.APP) {
            throw BusinessException.invalidFields(
                    List.of(new ApiError.FieldError("token", "앱으로 로그인했을 때만 등록할 수 있어요.")));
        }
        devices.save(sessionId, DeviceChannel.APP, token, null, null, clock.instant());
    }

    /** 브라우저 등록. 웹 로그인이 아니거나 정해 둔 푸시 서버의 주소가 아니면 거절한다 */
    public void registerBrowser(UUID sessionId, DeviceChannel channel, BrowserSubscriptionForm form) {
        List<ApiError.FieldError> errors = new ArrayList<>();
        if (!endpoints.allows(form.endpoint())) {
            errors.add(new ApiError.FieldError("endpoint", "이 브라우저에서는 알림을 켤 수 없어요."));
        }
        if (!isPublicKey(form.p256dh())) {
            errors.add(new ApiError.FieldError("p256dh", "구독 정보가 올바르지 않아요."));
        }
        if (!isAuthSecret(form.auth())) {
            errors.add(new ApiError.FieldError("auth", "구독 정보가 올바르지 않아요."));
        }
        if (!errors.isEmpty()) {
            throw BusinessException.invalidFields(errors);
        }
        if (sessions.lock(sessionId) == SessionKind.APP) {
            throw BusinessException.invalidFields(
                    List.of(new ApiError.FieldError("endpoint", "웹으로 로그인했을 때만 등록할 수 있어요.")));
        }
        devices.save(sessionId, channel, form.endpoint(), form.p256dh(), form.auth(), clock.instant());
    }

    // 곡선 위의 점이 아닌 키까지 라이브러리가 걸러 냄
    private static boolean isPublicKey(String p256dh) {
        if (p256dh == null) {
            return false;
        }
        try {
            PublicKeySources.ofUncompressedBytes(Base64.getUrlDecoder().decode(p256dh)).extract();
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static boolean isAuthSecret(String auth) {
        try {
            return auth != null && Base64.getUrlDecoder().decode(auth).length == AUTH_BYTES;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
