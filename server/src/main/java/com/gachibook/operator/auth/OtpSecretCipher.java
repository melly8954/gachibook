package com.gachibook.operator.auth;

import com.gachibook.common.login.LoginProperties;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.security.crypto.encrypt.AesBytesEncryptor;
import org.springframework.security.crypto.encrypt.AesBytesEncryptor.CipherAlgorithm;
import org.springframework.security.crypto.encrypt.BytesEncryptor;
import org.springframework.security.crypto.keygen.KeyGenerators;
import org.springframework.stereotype.Component;

/** OTP 비밀 값의 암호화. DB가 새어도 코드를 만들 수 없게 한다 (002 research R7) */
@Component
public class OtpSecretCipher {

    private final BytesEncryptor encryptor;

    public OtpSecretCipher(LoginProperties properties) {
        // 초기화 값을 지정하지 않으면 늘 0이라 GCM의 안전성이 깨짐
        this.encryptor = new AesBytesEncryptor(new SecretKeySpec(properties.otpEncryptionKeyBytes(), "AES"),
                KeyGenerators.secureRandom(16), CipherAlgorithm.GCM);
    }

    byte[] encrypt(byte[] secret) {
        return encryptor.encrypt(secret);
    }

    byte[] decrypt(byte[] encrypted) {
        return encryptor.decrypt(encrypted);
    }
}
