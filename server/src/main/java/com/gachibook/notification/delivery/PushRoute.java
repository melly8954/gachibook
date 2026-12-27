package com.gachibook.notification.delivery;

/** 푸시를 보내는 길. 길마다 전용 스레드가 있어 한쪽이 느려도 다른 쪽이 밀리지 않는다 (009 research R6) */
enum PushRoute {
    APP,
    WEB
}
