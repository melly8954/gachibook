package com.gachibook.common.time;

import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** 서버가 만드는 문구의 일시 표기 (001 FR-005). 화면의 표기는 packages/shared의 dateTime.ts에 있고 모양이 같다 */
public final class KoreanDateTime {

    private static final DateTimeFormatter GUEST =
            DateTimeFormatter.ofPattern("M월 d일 (E) a h:mm", Locale.KOREAN).withZone(ClockConfig.KST);
    private static final DateTimeFormatter ADMIN =
            DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm").withZone(ClockConfig.KST);

    private KoreanDateTime() {
    }

    /** 손님에게 보이는 일시. 예: 12월 20일 (일) 오후 2:00. 올해가 아니면 연도를 붙인다 */
    public static String forGuest(Instant value, Instant now) {
        ZonedDateTime date = value.atZone(ClockConfig.KST);
        String year = date.getYear() == now.atZone(ClockConfig.KST).getYear() ? "" : date.getYear() + "년 ";
        return year + GUEST.format(value);
    }

    /** 호스트 센터의 일시. 예: 2026-12-20 14:00 */
    public static String forAdmin(Instant value) {
        return ADMIN.format(value);
    }
}
