package com.gachibook.common.login;

import java.security.SecureRandom;

/** 임시 비밀번호 만들기. 값은 로그에 남기지 않는다 (002 research R8, 012 FR-005) */
public final class TemporaryPasswordGenerator {

    private static final int LENGTH = 16;
    // 옮겨 적을 때 헷갈리는 0, O, 1, l, I를 뺌
    private static final String CHARACTERS = "abcdefghijkmnopqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789!@#$%*?-+=";
    private static final SecureRandom RANDOM = new SecureRandom();

    private TemporaryPasswordGenerator() {
    }

    public static String generate() {
        // 자리를 정해 종류를 채우면 짐작하기 쉬워지므로, 규칙에 맞는 값이 나올 때까지 다시 뽑음
        while (true) {
            StringBuilder password = new StringBuilder(LENGTH);
            for (int i = 0; i < LENGTH; i++) {
                password.append(CHARACTERS.charAt(RANDOM.nextInt(CHARACTERS.length())));
            }
            if (PasswordPolicy.check(password.toString()).isEmpty()) {
                return password.toString();
            }
        }
    }
}
