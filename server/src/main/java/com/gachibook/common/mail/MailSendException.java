package com.gachibook.common.mail;

/** 메일을 보내지 못했을 때의 예외. 로그에 남으므로 받는 사람과 본문을 담지 않는다 */
public class MailSendException extends RuntimeException {

    public MailSendException(String message) {
        super(message);
    }

    public MailSendException(String message, Throwable cause) {
        super(message, cause);
    }
}
