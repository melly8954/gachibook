package com.gachibook.common.login;

import com.gachibook.common.security.PrincipalType;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Component;

/**
 * 접근 토큰 발급과 검증 (002 research R3)
 *
 * <p>누구의 어느 로그인인지만 담는다. 역할과 계정 상태는 요청마다 DB에서 읽는다.
 */
@Component
public class AccessTokens {

    private static final Duration LIFETIME = Duration.ofMinutes(10);
    private static final String TYPE = "typ";
    private static final String SESSION = "sid";

    /** 토큰이 가리키는 주체와 로그인 기록 */
    public record AccessToken(long principalId, UUID sessionId) {
    }

    private final JwtEncoder encoder;
    private final NimbusJwtDecoder decoder;
    private final Clock clock;

    public AccessTokens(LoginProperties properties, Clock clock) {
        SecretKey key = new SecretKeySpec(properties.jwtSecretBytes(), "HmacSHA256");
        this.clock = clock;
        this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        this.decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        // 기본 검증기는 시스템 시계를 쓰고 60초를 더 받아 줌
        JwtTimestampValidator expiry = new JwtTimestampValidator(Duration.ZERO);
        expiry.setClock(clock);
        decoder.setJwtValidator(expiry);
    }

    /** 토큰 발급 */
    public String issue(PrincipalType type, long principalId, UUID sessionId) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(Long.toString(principalId))
                .claim(TYPE, type.name())
                .claim(SESSION, sessionId.toString())
                .expiresAt(clock.instant().plus(LIFETIME))
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    /** 토큰 해석. 만료, 위조, 다른 주체 종류면 빈 값 */
    public Optional<AccessToken> read(String token, PrincipalType expected) {
        try {
            Jwt jwt = decoder.decode(token);
            if (jwt.getExpiresAt() == null || !expected.name().equals(jwt.getClaimAsString(TYPE))) {
                return Optional.empty();
            }
            return Optional.of(new AccessToken(Long.parseLong(jwt.getSubject()),
                    UUID.fromString(jwt.getClaimAsString(SESSION))));
        } catch (JwtException e) {
            return Optional.empty();
        }
    }
}
