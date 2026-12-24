package com.gachibook.common.mail;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Resend 설정. 키는 환경 변수로만 받는다 (004 research R6)
 *
 * @param from 보내는 주소
 */
@ConfigurationProperties("gachibook.mail")
public record MailProperties(String resendApiKey, String from) {

    // 키가 로그에 남지 않게 함
    @Override
    public String toString() {
        return "MailProperties[from=" + from + "]";
    }
}
