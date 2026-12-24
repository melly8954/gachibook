package com.gachibook.common.security;

import jakarta.servlet.http.HttpServletRequest;

/** 앱이 보낸 요청의 표시. 앱은 쿠키 대신 본문과 Authorization 헤더로 토큰을 주고받는다 (004 research R2) */
public final class AppClient {

    private static final String HEADER = "X-Client-Type";
    private static final String APP = "APP";

    private AppClient() {
    }

    public static boolean isApp(HttpServletRequest request) {
        return APP.equals(request.getHeader(HEADER));
    }
}
