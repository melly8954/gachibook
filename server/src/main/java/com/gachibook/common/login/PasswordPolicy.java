package com.gachibook.common.login;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * 비밀번호 규칙 (002 research R8, 004 C-08)
 *
 * <p>화면마다 말투가 다르므로 문구가 아니라 어긴 규칙을 돌려준다.
 */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 8;

    // bcrypt는 72바이트 뒤를 보지 않음
    private static final int MAX_BYTES = 72;

    public enum Violation {
        TOO_SHORT,
        TOO_LONG,
        MISSING_LETTER,
        MISSING_DIGIT,
        MISSING_SYMBOL
    }

    private PasswordPolicy() {
    }

    /** 어긴 규칙의 목록. 모두 지켰으면 비어 있다 */
    public static List<Violation> check(String password) {
        List<Violation> violations = new ArrayList<>();
        if (password.codePointCount(0, password.length()) < MIN_LENGTH) {
            violations.add(Violation.TOO_SHORT);
        }
        if (isTooLong(password)) {
            violations.add(Violation.TOO_LONG);
        }
        if (password.chars().noneMatch(c -> c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z')) {
            violations.add(Violation.MISSING_LETTER);
        }
        if (password.chars().noneMatch(c -> c >= '0' && c <= '9')) {
            violations.add(Violation.MISSING_DIGIT);
        }
        if (password.codePoints().allMatch(c -> Character.isLetterOrDigit(c) || Character.isWhitespace(c))) {
            violations.add(Violation.MISSING_SYMBOL);
        }
        return violations;
    }

    static boolean isTooLong(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES;
    }
}
