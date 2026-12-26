package com.gachibook.common.login;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/** 개발 PC에서 인증 코드, OTP 코드, 재설정 토큰 대신 쓰는 고정 코드 (001 research R16) */
@Component
public class LocalFixedCode {

    // test는 자동 테스트에서만 켜는 프로필
    private static final Set<String> ALLOWED_PROFILES = Set.of("local", "test");

    private final String code;

    LocalFixedCode(@Value("${gachibook.login.fixed-code:}") String code, Environment environment) {
        List<String> profiles = Arrays.asList(environment.getActiveProfiles());
        // 스테이징이나 운영에서 켜지면 남의 이메일로 가입하거나 OTP 없이 관리자로 로그인할 수 있음
        if (!code.isBlank() && (profiles.isEmpty() || !ALLOWED_PROFILES.containsAll(profiles))) {
            throw new IllegalStateException("gachibook.login.fixed-code는 local 프로필에서만 쓸 수 있다");
        }
        this.code = code;
    }

    /** 고정 코드. 정하지 않았으면 임의 값 */
    public String orElse(Supplier<String> random) {
        return code.isBlank() ? random.get() : code;
    }

    /** 고정 코드와 같은지 여부. 정하지 않았으면 늘 거짓 */
    public boolean matches(String input) {
        return !code.isBlank() && code.equals(input);
    }
}
