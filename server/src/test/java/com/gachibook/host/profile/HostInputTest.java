package com.gachibook.host.profile;

import static org.assertj.core.api.Assertions.assertThat;

import java.text.Normalizer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class HostInputTest {

    @ParameterizedTest
    @CsvSource({"010-1234-5678, 01012345678", "02-123-4567, 021234567", "' 02 1234 5678 ', 0212345678",
            "031-123-4567, 0311234567", "070-1234-5678, 07012345678"})
    void 연락처는_숫자만_남긴다(String input, String stored) {
        assertThat(HostPhone.isValid(input)).isTrue();
        assertThat(HostPhone.normalize(input)).isEqualTo(stored);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "02-12-3456", "010-1234-56789", "1588-1234", "+82-2-123-4567", "02.123.4567",
            "02-123-456a", "٠٢١٢٣٤٥٦٧"})
    void 연락처_모양이_아니면_받지_않는다(String input) {
        assertThat(HostPhone.isValid(input)).isFalse();
    }

    @Test
    void 사업자등록번호는_숫자_10자리다() {
        assertThat(BusinessNumber.isValid("123-45-67890")).isTrue();
        assertThat(BusinessNumber.isValid("1234567890")).isTrue();
        assertThat(BusinessNumber.normalize("123-45-67890")).isEqualTo("1234567890");

        assertThat(BusinessNumber.isValid(null)).isFalse();
        assertThat(BusinessNumber.isValid("123-45-6789")).isFalse();
        assertThat(BusinessNumber.isValid("123-45-678901")).isFalse();
        assertThat(BusinessNumber.isValid("123-45-6789a")).isFalse();
    }

    @Test
    void 활동명은_공백을_정리하고_1자에서_30자까지_받는다() {
        assertThat(ActivityName.normalize("  흙과 \t　 손 ")).isEqualTo("흙과 손");
        assertThat(ActivityName.normalize("\u00A0흙\u00A0\u00A0손\u00A0")).isEqualTo("흙 손");
        assertThat(ActivityName.normalize(decomposed("흙과 손"))).isEqualTo("흙과 손");
        assertThat(ActivityName.isValid("손")).isTrue();
        assertThat(ActivityName.isValid(" " + "가".repeat(30) + " ")).isTrue();
        assertThat(ActivityName.isValid(decomposed("각".repeat(30)))).isTrue();
        // DB는 글자 단위로 세므로 두 칸을 쓰는 글자도 하나로 셈
        assertThat(ActivityName.isValid("😀".repeat(30))).isTrue();

        assertThat(ActivityName.isValid("가".repeat(31))).isFalse();
        assertThat(ActivityName.isValid(" 　 \u00A0")).isFalse();
        assertThat(ActivityName.isValid(null)).isFalse();
    }

    @Test
    void 띄어쓰기와_대소문자와_한글_표현만_다르면_같은_이름이다() {
        String key = ActivityName.keyOf("흙과 손");
        assertThat(key).isEqualTo("흙과손");
        assertThat(ActivityName.keyOf("흙과손")).isEqualTo(key);
        assertThat(ActivityName.keyOf(" 흙 과　손 ")).isEqualTo(key);
        assertThat(ActivityName.keyOf(decomposed("흙과 손"))).isEqualTo(key);
        assertThat(ActivityName.keyOf("Clay CAFÉ")).isEqualTo(ActivityName.keyOf("claycafé"));
        assertThat(ActivityName.keyOf("흙과발")).isNotEqualTo(key);
    }

    @Test
    void 소문자로_바꾸면_길어져도_비교용_값은_60자를_넘지_않는다() {
        assertThat(ActivityName.keyOf("İ".repeat(30))).hasSizeGreaterThan(30).hasSizeLessThanOrEqualTo(60);
    }

    private static String decomposed(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD);
    }
}
