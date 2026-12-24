package com.gachibook.common.mail;

/** 보낼 메일 한 통 */
public record Mail(String to, String subject, String text) {

    // 이메일 주소와 인증 코드가 로그에 남지 않게 함
    @Override
    public String toString() {
        return "Mail[가림]";
    }
}
