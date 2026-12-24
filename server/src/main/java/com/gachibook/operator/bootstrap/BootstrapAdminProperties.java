package com.gachibook.operator.bootstrap;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** 최초 최고 관리자 설정. 환경 변수로만 받는다 (002 research R9) */
@ConfigurationProperties("gachibook.bootstrap-admin")
public record BootstrapAdminProperties(String email, String name, String password) {

    boolean isComplete() {
        return hasText(email) && hasText(name) && hasText(password);
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    // 개인정보와 비밀번호가 로그에 남지 않게 함
    @Override
    public String toString() {
        return "BootstrapAdminProperties[가림]";
    }
}
