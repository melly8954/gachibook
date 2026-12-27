package com.gachibook.common.push;

/**
 * 푸시로 보일 내용
 *
 * @param path 누르면 여는 웹의 경로
 */
public record PushContent(long notificationId, String title, String body, String path) {

    // 문구가 로그에 남지 않게 함 (009 research R6)
    @Override
    public String toString() {
        return "PushContent[notificationId=" + notificationId + "]";
    }
}
