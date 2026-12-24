package com.gachibook.member.account;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class PhoneNumberTest {

    @ParameterizedTest
    @CsvSource({"010-1234-5678, 01012345678", "' 010 1234 5678 ', 01012345678", "01012345678, 01012345678",
            "011-123-4567, 0111234567", "011-1234-5678, 01112345678", "016-123-4567, 0161234567",
            "017-123-4567, 0171234567", "018-123-4567, 0181234567", "019-1234-5678, 01912345678"})
    void 하이픈과_공백을_빼고_숫자만_남긴다(String input, String stored) {
        assertThat(PhoneNumber.isValid(input)).isTrue();
        assertThat(PhoneNumber.normalize(input)).isEqualTo(stored);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "010-123-4567", "010-1234-56789", "011-12-3456", "011-1234-56789", "012-1234-5678",
            "013-1234-5678", "014-1234-5678", "015-1234-5678", "02-1234-5678", "+82-10-1234-5678", "010.1234.5678",
            "010-1234-567a", "٠١٠١٢٣٤٥٦٧٨"})
    void 휴대폰_번호가_아니면_받지_않는다(String input) {
        assertThat(PhoneNumber.isValid(input)).isFalse();
    }

    @Test
    void 이름은_앞뒤_공백을_빼고_센다() {
        assertThat(MemberName.normalize("  김 가치 ")).isEqualTo("김 가치");
        assertThat(MemberName.isValid("김")).isTrue();
        assertThat(MemberName.isValid(" " + "가".repeat(50) + " ")).isTrue();
        // DB는 글자 단위로 세므로 두 칸을 쓰는 글자도 하나로 셈
        assertThat(MemberName.isValid("😀".repeat(50))).isTrue();

        assertThat(MemberName.isValid("가".repeat(51))).isFalse();
        assertThat(MemberName.isValid(" 　 ")).isFalse();
        assertThat(MemberName.isValid(null)).isFalse();
    }
}
