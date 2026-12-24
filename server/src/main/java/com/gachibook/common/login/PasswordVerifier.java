package com.gachibook.common.login;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** 저장된 비밀번호와 입력한 비밀번호의 비교 도구 */
@Component
public class PasswordVerifier {

    private final PasswordEncoder encoder;
    private final String unusedHash;

    public PasswordVerifier(PasswordEncoder encoder) {
        this.encoder = encoder;
        this.unusedHash = encoder.encode(TemporaryPasswordGenerator.generate());
    }

    /**
     * 비밀번호 확인
     *
     * @param hash 저장된 값. 계정이 없으면 null이며, 응답 시간으로 계정이 있는지 드러나지 않게 같은 계산을 한 뒤 거짓을 돌려준다
     */
    public boolean matches(String password, String hash) {
        boolean same = encoder.matches(password, hash == null ? unusedHash : hash);
        // 앞 72바이트만 같은 값이 맞는 것으로 처리되지 않게 함
        return same && hash != null && !PasswordPolicy.isTooLong(password);
    }
}
