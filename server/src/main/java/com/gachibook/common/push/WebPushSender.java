package com.gachibook.common.push;

/**
 * 브라우저 알림 발송. 구현은 gachibook.push.web.type 설정으로 고른다 (009 research R8)
 *
 * <p>응답을 기다리는 동안 DB 연결을 붙잡지 않게 트랜잭션 밖에서 부른다. 보내지 못해도 예외를 던지지 않고 결과로 돌려준다.
 */
public interface WebPushSender {

    /** 브라우저가 준 구독. 두 키는 Base64(URL)다 */
    record Subscription(String endpoint, String p256dh, String auth) {

        @Override
        public String toString() {
            return "Subscription[가림]";
        }
    }

    /** 브라우저 알림 하나 보내기. 여러 스레드가 함께 부를 수 있다 */
    PushResult send(Subscription subscription, PushContent content);
}
