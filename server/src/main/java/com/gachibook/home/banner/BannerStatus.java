package com.gachibook.home.banner;

import com.gachibook.home.ExposurePeriod;
import java.time.Instant;

/** 배너의 노출 상태. 저장하지 않고 조회할 때 정한다 (010 research R1) */
public enum BannerStatus {

    ENDED,
    UPCOMING,
    /** 연결 대상이 손님에게 보이지 않아 숨김 */
    TARGET_HIDDEN,
    LIVE;

    /** 위에서부터 처음 맞는 상태 */
    static BannerStatus of(ExposurePeriod period, boolean targetVisible, Instant now) {
        if (period.isEnded(now)) {
            return ENDED;
        }
        if (period.isUpcoming(now)) {
            return UPCOMING;
        }
        return targetVisible ? LIVE : TARGET_HIDDEN;
    }
}
