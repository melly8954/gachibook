package com.gachibook.member.passwordreset;

import com.gachibook.common.mail.Mail;

/** 비밀번호 재설정 메일 (004 research R5) */
final class PasswordResetMail {

    // 토큰이 접속 기록에 남지 않게 서버로 보내지 않는 # 뒤에 둠
    private static final String PATH = "/password-reset/confirm#token=";

    private PasswordResetMail() {
    }

    static Mail of(String email, String webBaseUrl, String token) {
        return new Mail(email, "[가치북] 비밀번호 재설정", """
                안녕하세요, 가치북이에요.

                아래 링크에서 새 비밀번호를 정해 주세요.

                %s

                링크는 %d분 동안 한 번만 쓸 수 있어요. 새로 받으면 이전 링크는 쓸 수 없어요.
                직접 요청하지 않았다면 이 메일을 무시해 주세요. 비밀번호는 바뀌지 않아요.
                """.formatted(webBaseUrl + PATH + token, PasswordReset.LIFETIME.toMinutes()));
    }
}
