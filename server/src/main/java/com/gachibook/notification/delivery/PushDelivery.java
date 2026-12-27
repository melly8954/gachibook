package com.gachibook.notification.delivery;

import com.gachibook.common.push.PushContent;

/**
 * 보내려고 집은 발송 한 건 (009 data-model 4장)
 *
 * @param attempt 몇 번째로 보내는지. 늦게 돌아온 앞의 결과를 가려내는 데도 쓴다
 * @param address 푸시 토큰 또는 구독 주소
 */
record PushDelivery(long id, long deviceId, int attempt, String address, String p256dh, String auth,
        PushContent content) {

    // 토큰, 구독 주소, 문구가 로그에 남지 않게 함 (009 research R6)
    @Override
    public String toString() {
        return "PushDelivery[id=" + id + "]";
    }
}
