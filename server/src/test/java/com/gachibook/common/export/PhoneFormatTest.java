package com.gachibook.common.export;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** 원본 파일에 적는 연락처 (011 research R7). 예는 packages/shared/src/format/phone.test.ts와 같다 */
class PhoneFormatTest {

    @ParameterizedTest
    @CsvSource({"01012345678, 010-1234-5678", "0111234567, 011-123-4567", "01912345678, 019-1234-5678",
            "021234567, 02-123-4567", "0212345678, 02-1234-5678", "0311234567, 031-123-4567",
            "03112345678, 031-1234-5678", "07012345678, 070-1234-5678"})
    void 하이픈을_넣는다(String stored, String expected) {
        assertThat(PhoneFormat.format(stored)).isEqualTo(expected);
    }
}
