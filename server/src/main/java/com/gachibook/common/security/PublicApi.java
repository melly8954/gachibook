package com.gachibook.common.security;

import java.util.regex.Pattern;
import org.springframework.http.HttpMethod;

/** 로그인 없이 허용하는 API 하나. 목록은 {@link PublicApis}에 있다 */
public record PublicApi(HttpMethod method, String pattern) {

    // 넓은 패턴 하나로 다른 API까지 열리지 않게 **와 첫 칸의 변수, 호스트 영역을 받지 않음
    private static final Pattern ALLOWED =
            Pattern.compile("/api/(?!host(/|$))[a-z0-9-]+(/([a-z0-9-]+|\\{[A-Za-z]+}))*");

    public PublicApi {
        if (method == null || !ALLOWED.matcher(pattern).matches()) {
            throw new IllegalArgumentException("로그인 없이 열 수 없는 API: " + method + " " + pattern);
        }
    }
}
