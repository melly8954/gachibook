package com.gachibook.common.mail;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/** Resend로 보내는 구현 (004 research R6) */
@Component
@ConditionalOnProperty(name = "gachibook.mail.type", havingValue = "resend")
@EnableConfigurationProperties(MailProperties.class)
class ResendMailSender implements MailSender {

    static final Duration RESPONSE_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    private static final String RESEND = "https://api.resend.com";

    record Request(String from, List<String> to, String subject, String text) {
    }

    private final RestClient client;
    private final String from;

    @Autowired
    ResendMailSender(MailProperties properties) {
        this(properties, RESEND, RESPONSE_TIMEOUT);
    }

    ResendMailSender(MailProperties properties, String baseUrl, Duration responseTimeout) {
        if (!StringUtils.hasText(properties.resendApiKey()) || !StringUtils.hasText(properties.from())) {
            throw new IllegalStateException("환경 변수 RESEND_API_KEY와 MAIL_FROM을 넣어야 한다");
        }
        this.from = properties.from();
        var requests = new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build());
        requests.setReadTimeout(responseTimeout);
        this.client = RestClient.builder().baseUrl(baseUrl).requestFactory(requests)
                .defaultHeaders(headers -> headers.setBearerAuth(properties.resendApiKey()))
                .build();
    }

    @Override
    public void send(Mail mail) {
        try {
            client.post().uri("/emails").contentType(MediaType.APPLICATION_JSON)
                    .body(new Request(from, List.of(mail.to()), mail.subject(), mail.text()))
                    .retrieve().toBodilessEntity();
        } catch (RestClientResponseException e) {
            // 응답 본문에 받는 사람이 들어 있을 수 있어 원래 예외를 버림
            throw new MailSendException("Resend가 메일을 거절함: " + e.getStatusCode().value());
        } catch (RestClientException e) {
            throw new MailSendException("Resend에 연결하지 못함", e);
        }
    }
}
