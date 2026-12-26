package com.gachibook.program.search;

import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 이어 불러올 자리 (007 research R4)
 *
 * @param bookable 마지막 항목에 신청 가능한 일정이 있었는지. 일정순에서만 뜻이 있다
 * @param value 마지막 항목의 정렬 값. 가격이거나, 시각이면 DB와 같은 마이크로초다
 * @param id 마지막 항목의 번호
 */
record ProgramCursor(ProgramSort sort, boolean bookable, long value, long id) {

    private static final Pattern FORMAT = Pattern.compile("([^|]+)\\|([01])\\|(\\d{1,19})\\|(\\d{1,19})");

    static ProgramCursor ofTime(ProgramSort sort, boolean bookable, Instant time, long id) {
        return new ProgramCursor(sort, bookable, ChronoUnit.MICROS.between(Instant.EPOCH, time), id);
    }

    static ProgramCursor ofPrice(ProgramSort sort, int price, long id) {
        return new ProgramCursor(sort, true, price, id);
    }

    Instant time() {
        return Instant.EPOCH.plus(value, ChronoUnit.MICROS);
    }

    int price() {
        return Math.toIntExact(value);
    }

    String encode() {
        String text = sort.text() + "|" + (bookable ? 1 : 0) + "|" + value + "|" + id;
        return Base64.getUrlEncoder().withoutPadding().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }

    /** 읽을 수 없거나 요청의 정렬과 다른 커서는 거절 */
    static ProgramCursor decode(String encoded, ProgramSort sort) {
        try {
            String text = new String(Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8);
            Matcher matcher = FORMAT.matcher(text);
            if (matcher.matches() && matcher.group(1).equals(sort.text())) {
                ProgramCursor cursor = new ProgramCursor(sort, matcher.group(2).equals("1"),
                        Long.parseLong(matcher.group(3)), Long.parseLong(matcher.group(4)));
                if (cursor.isInRange()) {
                    return cursor;
                }
            }
        } catch (IllegalArgumentException e) {
            // Base64나 숫자로 읽을 수 없는 값. 아래에서 함께 거절
        }
        throw new BusinessException(ErrorCode.BAD_REQUEST);
    }

    private boolean isInRange() {
        boolean isPrice = sort == ProgramSort.PRICE_ASC || sort == ProgramSort.PRICE_DESC;
        return !isPrice || value <= Integer.MAX_VALUE;
    }
}
