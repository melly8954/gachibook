package com.gachibook.home;

import com.gachibook.common.response.ApiError.FieldError;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/** 배너와 추천의 노출 기간. 시작을 포함하고 끝을 포함하지 않는다 (010 research R1, R10) */
public record ExposurePeriod(Instant startsAt, Instant endsAt) {

    // DB와 응답이 함께 다룰 수 있는 마지막 시각
    private static final Instant LAST = Instant.parse("9999-12-31T00:00:00Z");

    /** 저장할 수 없는 값이면 errors에 더함. 이미 지난 기간은 저장할 수 있다 */
    public void check(List<FieldError> errors) {
        boolean startUsable = isUsable(startsAt);
        boolean endUsable = isUsable(endsAt);
        if (!startUsable) {
            errors.add(new FieldError("startsAt", "일시를 분 단위로 다시 입력해 주십시오."));
        }
        if (!endUsable) {
            errors.add(new FieldError("endsAt", "일시를 분 단위로 다시 입력해 주십시오."));
        }
        if (startUsable && endUsable && !endsAt.isAfter(startsAt)) {
            errors.add(new FieldError("endsAt", "노출 끝은 시작보다 뒤여야 합니다."));
        }
    }

    public boolean isUpcoming(Instant now) {
        return startsAt.isAfter(now);
    }

    public boolean isEnded(Instant now) {
        return !endsAt.isAfter(now);
    }

    private static boolean isUsable(Instant at) {
        return at.isAfter(Instant.EPOCH) && at.isBefore(LAST) && at.equals(at.truncatedTo(ChronoUnit.MINUTES));
    }
}
