package com.gachibook.common.privacy;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** 기록에 적을 검색어 가리기 (012 FR-002, research R8) */
class KeywordMaskTest {

    @ParameterizedTest
    @CsvSource({"hong@example.com, ho***@example.com", "ho@example.com, h***@example.com", "hong, ho***",
            "' hong ', ho***", "ho, h***", "hong@, ho***@", "@example.com, ***@example.com"})
    void 이메일은_아이디의_앞만_남긴다(String keyword, String masked) {
        assertThat(KeywordMask.email(keyword)).isEqualTo(masked);
    }

    @ParameterizedTest
    @CsvSource({"010-1234-5678, 010-****-5678", "01012345678, 010-****-5678", "0111234567, 011-****-4567",
            "010123456, ****56", "1234-5678, ****78", "1234, ****34", "123, ****", "-, ****", "김가치, ****",
            "010-1234-567팔, ****"})
    void 연락처는_긴_번호만_끝_네_자리를_남긴다(String keyword, String masked) {
        assertThat(KeywordMask.phone(keyword)).isEqualTo(masked);
    }

    @ParameterizedTest
    @CsvSource({"김가치, 김***", "' 김가치 ', 김***", "가치, 가***", "김, ***", "😀가, 😀***", "😀, ***"})
    void 이름은_첫_글자만_남긴다(String keyword, String masked) {
        assertThat(KeywordMask.name(keyword)).isEqualTo(masked);
    }
}
