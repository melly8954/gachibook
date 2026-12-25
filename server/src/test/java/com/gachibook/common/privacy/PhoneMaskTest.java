package com.gachibook.common.privacy;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PhoneMaskTest {

    @ParameterizedTest
    @CsvSource({"01012345678, 010-****-5678", "0111234567, 011-****-4567", "021234567, 02-****-4567",
            "0212345678, 02-****-5678", "0311234567, 031-****-4567", "03112345678, 031-****-5678",
            "07012345678, 070-****-5678"})
    void 앞_번호와_끝_네_자리만_남긴다(String phone, String expected) {
        assertThat(PhoneMask.mask(phone)).isEqualTo(expected);
    }
}
