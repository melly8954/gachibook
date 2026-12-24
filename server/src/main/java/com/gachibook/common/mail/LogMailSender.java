package com.gachibook.common.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** 메일을 보내지 않고 로그에 남기는 구현. 인증 코드가 그대로 남으므로 개발 PC에서만 쓴다 */
@Component
@ConditionalOnProperty(name = "gachibook.mail.type", havingValue = "log")
class LogMailSender implements MailSender {

    private static final Logger log = LoggerFactory.getLogger(LogMailSender.class);

    @Override
    public void send(Mail mail) {
        log.info("메일\n받는 사람: {}\n제목: {}\n\n{}", mail.to(), mail.subject(), mail.text());
    }
}
