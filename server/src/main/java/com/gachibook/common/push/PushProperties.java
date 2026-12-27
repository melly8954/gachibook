package com.gachibook.common.push;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.StringUtils;

/** 푸시 설정. 키는 환경 변수로만 받는다 (009 research R7, R8) */
@ConfigurationProperties("gachibook.push")
public record PushProperties(@DefaultValue App app, @DefaultValue Web web) {

    public record App(String expoAccessToken) {

        // 키가 로그에 남지 않게 함
        @Override
        public String toString() {
            return "App[가림]";
        }
    }

    /**
     * @param vapidSubject 푸시 서버가 연락할 주소
     * @param allowedHosts 구독 주소로 받을 호스트. {@code *.}로 시작하면 그 아래 이름을 모두 받는다
     */
    public record Web(String vapidPublicKey, String vapidPrivateKey, String vapidSubject,
            @DefaultValue List<String> allowedHosts) {

        /** 브라우저가 구독할 때 쓰는 공개 키. 넣지 않은 환경이면 null */
        public String publicKeyOrNull() {
            return StringUtils.hasText(vapidPublicKey) ? vapidPublicKey : null;
        }

        @Override
        public String toString() {
            return "Web[가림]";
        }
    }
}
