package com.gachibook.common.push;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** 브라우저 알림을 보내지 않고 로그에 남기는 구현 */
@Component
@ConditionalOnProperty(name = "gachibook.push.web.type", havingValue = "log")
class LogWebPushSender implements WebPushSender {

    private static final Logger log = LoggerFactory.getLogger(LogWebPushSender.class);

    @Override
    public PushResult send(Subscription subscription, PushContent content) {
        log.info("브라우저 알림: 알림 {}", content.notificationId());
        return PushResult.sent(null);
    }
}
