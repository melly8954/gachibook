package com.gachibook.common.login;

import java.util.Locale;

/** 로그인에 쓰는 이메일의 저장 형태 */
public final class LoginEmail {

    public static final int MAX_LENGTH = 254;

    private LoginEmail() {
    }

    /** 앞뒤 공백을 빼고 소문자로 바꾼 값. 대소문자만 다른 이메일은 같은 이메일로 본다 (002 data-model 1장) */
    public static String normalize(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
