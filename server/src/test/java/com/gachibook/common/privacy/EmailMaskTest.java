package com.gachibook.common.privacy;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class EmailMaskTest {

    @ParameterizedTest
    @CsvSource({"h@example.com, h***@example.com", "ho@example.com, h***@example.com",
            "hon@example.com, ho***@example.com", "honggildong@example.com, ho***@example.com"})
    void 아이디의_앞_글자와_도메인만_남긴다(String email, String expected) {
        assertThat(EmailMask.mask(email)).isEqualTo(expected);
    }
}
