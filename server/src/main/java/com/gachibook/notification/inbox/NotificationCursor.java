package com.gachibook.notification.inbox;

import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.regex.Pattern;

/**
 * 이어 불러올 자리
 *
 * @param id 마지막 항목의 번호
 */
record NotificationCursor(long id) {

    private static final Pattern FORMAT = Pattern.compile("\\d{1,18}");

    String encode() {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(Long.toString(id).getBytes(StandardCharsets.UTF_8));
    }

    /** 읽을 수 없는 커서는 거절 */
    static NotificationCursor decode(String encoded) {
        try {
            String text = new String(Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8);
            if (FORMAT.matcher(text).matches()) {
                return new NotificationCursor(Long.parseLong(text));
            }
        } catch (IllegalArgumentException e) {
            // Base64로 읽을 수 없는 값. 아래에서 함께 거절
        }
        throw new BusinessException(ErrorCode.BAD_REQUEST);
    }
}
