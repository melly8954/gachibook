package com.gachibook.common.login;

import static com.gachibook.common.security.PrincipalType.MEMBER;
import static com.gachibook.common.security.PrincipalType.OPERATOR;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import com.gachibook.support.MutableClock;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class AccessTokensTest {

    private static final UUID SESSION = UUID.randomUUID();

    private final MutableClock clock = new MutableClock();
    private final AccessTokens tokens = new AccessTokens(properties("a".repeat(32)), clock);

    // 만료 직전과 직후를 볼 때 실제로 흐른 시간이 섞이지 않게 고정
    @BeforeEach
    void fixClock() {
        clock.setTo(Instant.parse("2026-12-24T03:00:00Z"));
    }

    @Test
    void 담은_값을_그대로_읽는다() {
        String token = tokens.issue(OPERATOR, 7, SESSION);

        assertThat(tokens.read(token, OPERATOR)).contains(new AccessTokens.AccessToken(7, SESSION));
    }

    @Test
    void 이름이나_역할은_담지_않는다() {
        String payload = new String(Base64.getUrlDecoder().decode(tokens.issue(OPERATOR, 7, SESSION).split("\\.")[1]),
                StandardCharsets.UTF_8);

        assertThat(payload).matches("\\{(\"(sub|typ|sid|exp)\":[^,]+,?){4}}");
    }

    @Test
    void 십_분이_지나면_읽지_않는다() {
        String token = tokens.issue(OPERATOR, 7, SESSION);

        clock.advance(Duration.ofMinutes(10).minusSeconds(1));
        assertThat(tokens.read(token, OPERATOR)).isPresent();
        clock.advance(Duration.ofSeconds(2));
        assertThat(tokens.read(token, OPERATOR)).isEmpty();
    }

    @Test
    void 다른_주체_종류의_토큰은_읽지_않는다() {
        assertThat(tokens.read(tokens.issue(OPERATOR, 7, SESSION), MEMBER)).isEmpty();
    }

    @Test
    void 위조하거나_다른_키로_만든_토큰은_읽지_않는다() {
        String token = tokens.issue(OPERATOR, 7, SESSION);
        String other = tokens.issue(OPERATOR, 8, SESSION);
        String mixed = other.substring(0, other.lastIndexOf('.')) + token.substring(token.lastIndexOf('.'));

        assertThat(tokens.read(mixed, OPERATOR)).isEmpty();
        assertThat(tokens.read(new AccessTokens(properties("b".repeat(32)), clock).issue(OPERATOR, 7, SESSION),
                OPERATOR)).isEmpty();
        assertThat(tokens.read("", OPERATOR)).isEmpty();
        assertThat(tokens.read("a.b.c", OPERATOR)).isEmpty();
        // 서명하지 않은 토큰(alg=none)
        String unsigned = Base64.getUrlEncoder().withoutPadding().encodeToString("{\"alg\":\"none\"}".getBytes())
                + "." + token.split("\\.")[1] + ".";
        assertThat(tokens.read(unsigned, OPERATOR)).isEmpty();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "c2hvcnQ=", "base64가 아닌 값"})
    void 서명_키가_없거나_짧으면_만들지_않고_값을_보이지_않는다(String secret) {
        assertThatIllegalStateException()
                .isThrownBy(() -> new AccessTokens(new LoginProperties(secret, "", true), clock))
                .withMessageContaining("JWT_SECRET")
                .withMessageNotContaining("c2hvcnQ")
                .withNoCause();
    }

    private static LoginProperties properties(String secret) {
        return new LoginProperties(Base64.getEncoder().encodeToString(secret.getBytes()), "", true);
    }
}
