package com.gachibook.member.signup;

import com.gachibook.common.mail.Mail;

/** 가입 인증 코드 메일. 이미 가입한 이메일에도 같은 내용을 보내므로 가입 여부를 적지 않는다 (004 research R4) */
final class SignupMail {

    private SignupMail() {
    }

    static Mail of(String email, String code) {
        return new Mail(email, "[가치북] 이메일 인증 코드", """
                안녕하세요, 가치북이에요.

                아래 인증 코드를 가입 화면에 입력해 주세요.

                %s

                코드는 %d분 동안 쓸 수 있어요. 새로 받으면 이전 코드는 쓸 수 없어요.
                직접 요청하지 않았다면 이 메일을 무시해 주세요.
                """.formatted(code, EmailVerification.CODE_LIFETIME.toMinutes()));
    }
}
