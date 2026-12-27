package com.gachibook.notification.device;

import com.gachibook.common.push.PushProperties;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Locale;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

/** 구독 주소의 제한. 사용자가 보낸 주소로 서버가 요청을 보내므로 브라우저의 푸시 서버만 받는다 (009 research R8) */
@Component
@EnableConfigurationProperties(PushProperties.class)
class PushEndpointRule {

    private static final int MAX_LENGTH = 1000;
    private static final int HTTPS_PORT = 443;

    private final List<String> allowedHosts;

    PushEndpointRule(PushProperties properties) {
        this.allowedHosts = properties.web().allowedHosts();
    }

    boolean allows(String endpoint) {
        if (endpoint == null || endpoint.length() > MAX_LENGTH) {
            return false;
        }
        try {
            URI uri = new URI(endpoint);
            return "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null && uri.getRawUserInfo() == null
                    && (uri.getPort() == -1 || uri.getPort() == HTTPS_PORT)
                    && isAllowedHost(uri.getHost().toLowerCase(Locale.ROOT));
        } catch (URISyntaxException e) {
            return false;
        }
    }

    private boolean isAllowedHost(String host) {
        return allowedHosts.stream().anyMatch(allowed -> allowed.startsWith("*.")
                ? host.endsWith(allowed.substring(1)) : host.equals(allowed));
    }
}
