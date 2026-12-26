package com.gachibook.booking.guest;

import com.gachibook.booking.guest.MyBookingQuery.Tab;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 이어 불러올 자리 (008 research R12)
 *
 * @param micros 마지막 항목의 정렬 시각. DB와 같은 마이크로초다
 * @param id 마지막 항목의 번호
 */
record BookingCursor(Tab tab, long micros, long id) {

    private static final Pattern FORMAT = Pattern.compile("([A-Z]+)\\|(\\d{1,18})\\|(\\d{1,18})");

    static BookingCursor of(Tab tab, Instant time, long id) {
        return new BookingCursor(tab, ChronoUnit.MICROS.between(Instant.EPOCH, time), id);
    }

    Instant time() {
        return Instant.EPOCH.plus(micros, ChronoUnit.MICROS);
    }

    String encode() {
        String text = tab + "|" + micros + "|" + id;
        return Base64.getUrlEncoder().withoutPadding().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }

    /** 읽을 수 없거나 요청의 탭과 다른 커서는 거절 */
    static BookingCursor decode(String encoded, Tab tab) {
        try {
            Matcher matcher = FORMAT.matcher(
                    new String(Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8));
            if (matcher.matches() && matcher.group(1).equals(tab.name())) {
                return new BookingCursor(tab, Long.parseLong(matcher.group(2)), Long.parseLong(matcher.group(3)));
            }
        } catch (IllegalArgumentException e) {
            // Base64로 읽을 수 없는 값. 아래에서 함께 거절
        }
        throw new BusinessException(ErrorCode.BAD_REQUEST);
    }
}
