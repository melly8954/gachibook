package com.gachibook.operator.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import com.gachibook.common.login.LoginProperties;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TotpServiceTest {

    // RFC 6238 부록 B의 SHA-1 시험 키
    private static final byte[] SECRET = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);

    private final TotpService totp = new TotpService();

    // 표준의 8자리 시험 값에서 뒤 6자리. 자릿수만 줄이면 같은 계산의 나머지다
    @ParameterizedTest
    @CsvSource({"59,287082", "1111111109,081804", "1111111111,050471", "1234567890,005924", "2000000000,279037",
            "20000000000,353130"})
    void 표준의_시험_값과_같다(long seconds, String code) {
        assertThat(totp.findStep(SECRET, code, Instant.ofEpochSecond(seconds), null)).hasValue(seconds / 30);
    }

    @Test
    void 앞뒤_한_칸까지만_받는다() {
        // 59초(1번 칸)의 코드
        assertThat(totp.findStep(SECRET, "287082", Instant.ofEpochSecond(0), null)).hasValue(1L);
        assertThat(totp.findStep(SECRET, "287082", Instant.ofEpochSecond(89), null)).hasValue(1L);
        assertThat(totp.findStep(SECRET, "287082", Instant.ofEpochSecond(90), null)).isEmpty();
        assertThat(totp.findStep(SECRET, "287083", Instant.ofEpochSecond(59), null)).isEmpty();
    }

    @Test
    void 마지막으로_쓴_칸보다_뒤만_받는다() {
        assertThat(totp.findStep(SECRET, "287082", Instant.ofEpochSecond(59), 0L)).hasValue(1L);
        assertThat(totp.findStep(SECRET, "287082", Instant.ofEpochSecond(59), 1L)).isEmpty();
    }

    @Test
    void 비밀_값은_160비트이고_매번_다르다() {
        assertThat(totp.newSecret()).hasSize(20).isNotEqualTo(totp.newSecret());
    }

    @Test
    void 저장하는_값은_암호문이고_같은_값도_매번_다르다() {
        OtpSecretCipher cipher = cipher("k".repeat(32));
        byte[] first = cipher.encrypt(SECRET);
        byte[] second = cipher.encrypt(SECRET);

        assertThat(first).isNotEqualTo(second);
        assertThat(new String(first, StandardCharsets.ISO_8859_1)).doesNotContain("1234567890");
        assertThat(cipher.decrypt(first)).isEqualTo(SECRET);
        assertThat(cipher.decrypt(second)).isEqualTo(SECRET);
    }

    @Test
    void 고친_암호문이나_다른_키는_풀지_않는다() {
        byte[] encrypted = cipher("k".repeat(32)).encrypt(SECRET);
        assertThatIllegalStateException().isThrownBy(() -> cipher("x".repeat(32)).decrypt(encrypted));
        encrypted[encrypted.length - 1] ^= 1;
        assertThatIllegalStateException().isThrownBy(() -> cipher("k".repeat(32)).decrypt(encrypted));
    }

    @Test
    void 키가_32바이트가_아니면_만들지_않는다() {
        assertThatIllegalStateException().isThrownBy(() -> cipher("k".repeat(16)))
                .withMessageContaining("OTP_ENCRYPTION_KEY");
    }

    private static OtpSecretCipher cipher(String key) {
        return new OtpSecretCipher(
                new LoginProperties("", Base64.getEncoder().encodeToString(key.getBytes()), true));
    }
}
