package com.gachibook.common.login;

import static com.gachibook.common.login.PasswordPolicy.Violation.MISSING_DIGIT;
import static com.gachibook.common.login.PasswordPolicy.Violation.MISSING_LETTER;
import static com.gachibook.common.login.PasswordPolicy.Violation.MISSING_SYMBOL;
import static com.gachibook.common.login.PasswordPolicy.Violation.TOO_LONG;
import static com.gachibook.common.login.PasswordPolicy.Violation.TOO_SHORT;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PasswordPolicyTest {

    @Test
    void 규칙을_지킨_비밀번호는_받는다() {
        assertThat(PasswordPolicy.check("abcde1!x")).isEmpty();
        assertThat(PasswordPolicy.check("a1!" + "x".repeat(69))).isEmpty();
    }

    @Test
    void 어긴_규칙을_알려_준다() {
        assertThat(PasswordPolicy.check("abcd1!x")).containsExactly(TOO_SHORT);
        assertThat(PasswordPolicy.check("1234567!")).containsExactly(MISSING_LETTER);
        assertThat(PasswordPolicy.check("비밀번호입니다1!")).containsExactly(MISSING_LETTER);
        assertThat(PasswordPolicy.check("abcdefg!")).containsExactly(MISSING_DIGIT);
        assertThat(PasswordPolicy.check("abcdefg1")).containsExactly(MISSING_SYMBOL);
        assertThat(PasswordPolicy.check("abcdefg 1")).containsExactly(MISSING_SYMBOL);
        assertThat(PasswordPolicy.check("")).containsExactly(TOO_SHORT, MISSING_LETTER, MISSING_DIGIT, MISSING_SYMBOL);
    }

    @Test
    void 길이의_상한은_글자가_아니라_바이트로_센다() {
        assertThat(PasswordPolicy.check("a1!" + "x".repeat(70))).containsExactly(TOO_LONG);
        // 한글 한 글자는 3바이트
        assertThat(PasswordPolicy.check("a1!" + "가".repeat(23))).isEmpty();
        assertThat(PasswordPolicy.check("a1!" + "가".repeat(24))).containsExactly(TOO_LONG);
    }

    @Test
    void 임시_비밀번호는_규칙에_맞고_헷갈리는_글자가_없다() {
        Set<String> made = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            String password = TemporaryPasswordGenerator.generate();
            assertThat(password).hasSize(16).doesNotContainPattern("[0O1lI]");
            assertThat(PasswordPolicy.check(password)).isEmpty();
            made.add(password);
        }
        assertThat(made).hasSize(1000);
    }
}
