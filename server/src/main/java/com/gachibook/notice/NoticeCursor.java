package com.gachibook.notice;

import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 손님 목록을 이어 불러올 자리. 마지막 공지의 정렬 값이다 (010 research R4) */
record NoticeCursor(boolean pinned, Instant publishAt, long id) {

    // 시각은 DB와 같은 마이크로초
    private static final Pattern FORMAT = Pattern.compile("([01])\\|(\\d{1,19})\\|(\\d{1,19})");

    String encode() {
        String text = (pinned ? 1 : 0) + "|" + ChronoUnit.MICROS.between(Instant.EPOCH, publishAt) + "|" + id;
        return Base64.getUrlEncoder().withoutPadding().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }

    /** 읽을 수 없는 커서는 거절 */
    static NoticeCursor decode(String encoded) {
        try {
            Matcher matcher = FORMAT.matcher(
                    new String(Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8));
            if (matcher.matches()) {
                return new NoticeCursor(matcher.group(1).equals("1"),
                        Instant.EPOCH.plus(Long.parseLong(matcher.group(2)), ChronoUnit.MICROS),
                        Long.parseLong(matcher.group(3)));
            }
        } catch (IllegalArgumentException e) {
            // Base64나 숫자로 읽을 수 없는 값. 아래에서 함께 거절
        }
        throw new BusinessException(ErrorCode.BAD_REQUEST);
    }
}
