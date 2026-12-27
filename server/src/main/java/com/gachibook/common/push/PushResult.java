package com.gachibook.common.push;

/**
 * 푸시 한 건을 보낸 결과
 *
 * @param ticketId 나중에 도착을 확인할 접수 번호. 없으면 null
 * @param reason 실패의 종류. 로그에 남으므로 토큰, 구독 주소, 문구를 담지 않는다. 성공이면 null
 */
public record PushResult(Status status, String ticketId, String reason) {

    public enum Status {
        SENT,
        /** 잠시 뒤 다시 보낼 수 있는 실패 */
        RETRY,
        /** 다시 보내도 같은 실패 */
        REJECTED,
        /** 기기가 없어짐. 등록을 지워야 한다 */
        GONE
    }

    public static PushResult sent(String ticketId) {
        return new PushResult(Status.SENT, ticketId, null);
    }

    public static PushResult retry(String reason) {
        return new PushResult(Status.RETRY, null, reason);
    }

    public static PushResult rejected(String reason) {
        return new PushResult(Status.REJECTED, null, reason);
    }

    public static PushResult gone(String reason) {
        return new PushResult(Status.GONE, null, reason);
    }
}
