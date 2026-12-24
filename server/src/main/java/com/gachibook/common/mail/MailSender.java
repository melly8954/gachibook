package com.gachibook.common.mail;

/** 메일 발송. 구현은 gachibook.mail.type 설정으로 고른다 (004 research R6) */
public interface MailSender {

    /**
     * 메일 보내기
     *
     * <p>응답을 기다리는 동안 DB 연결을 붙잡지 않게 트랜잭션 밖에서 부른다.
     *
     * @throws MailSendException 보내지 못했을 때
     */
    void send(Mail mail);
}
