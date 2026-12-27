package com.gachibook.common.push;

import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** 푸시를 보내지 않고 로그에 남기는 구현 */
@Component
@ConditionalOnProperty(name = "gachibook.push.app.type", havingValue = "log")
class LogAppPushSender implements AppPushSender {

    private static final Logger log = LoggerFactory.getLogger(LogAppPushSender.class);

    @Override
    public List<PushResult> send(List<AppPush> pushes) {
        return pushes.stream().map(push -> {
            log.info("앱 푸시: 알림 {}", push.content().notificationId());
            return PushResult.sent(null);
        }).toList();
    }

    @Override
    public Map<String, PushResult> findReceipts(List<String> ticketIds) {
        return Map.of();
    }
}
