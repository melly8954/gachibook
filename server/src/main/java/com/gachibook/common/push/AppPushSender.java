package com.gachibook.common.push;

import java.util.List;
import java.util.Map;

/**
 * 앱 푸시 발송. 구현은 gachibook.push.app.type 설정으로 고른다 (009 research R7)
 *
 * <p>응답을 기다리는 동안 DB 연결을 붙잡지 않게 트랜잭션 밖에서 부른다. 보내지 못해도 예외를 던지지 않고 결과로 돌려준다.
 */
public interface AppPushSender {

    /** 한 번에 보낼 수 있는 수 */
    int MAX_MESSAGES = 100;
    /** 한 번에 도착을 확인할 수 있는 수 */
    int MAX_RECEIPTS = 1000;

    record AppPush(String token, PushContent content) {

        @Override
        public String toString() {
            return "AppPush[" + content + "]";
        }
    }

    /** 푸시 보내기. 결과는 보낸 순서와 같다 */
    List<PushResult> send(List<AppPush> pushes);

    /** 접수 번호마다의 도착 결과. 아직 모르는 번호는 넣지 않고, 확인 자체를 못 했으면 비어 있다 */
    Map<String, PushResult> findReceipts(List<String> ticketIds);
}
