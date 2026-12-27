package com.gachibook.common.push;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Expo로 보내는 구현 (009 research R7) */
@Component
@ConditionalOnProperty(name = "gachibook.push.app.type", havingValue = "expo")
@EnableConfigurationProperties(PushProperties.class)
class ExpoAppPushSender implements AppPushSender {

    static final Duration RESPONSE_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    private static final String EXPO = "https://exp.host";

    record Message(String to, String title, String body, Data data) {
    }

    record Data(long notificationId, String path) {
    }

    record Tickets(List<String> ids) {
    }

    private final RestClient client;

    @Autowired
    ExpoAppPushSender(PushProperties properties) {
        this(properties, EXPO, RESPONSE_TIMEOUT);
    }

    ExpoAppPushSender(PushProperties properties, String baseUrl, Duration responseTimeout) {
        String accessToken = properties.app().expoAccessToken();
        if (!StringUtils.hasText(accessToken)) {
            throw new IllegalStateException("환경 변수 EXPO_ACCESS_TOKEN을 넣어야 한다");
        }
        var requests = new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build());
        requests.setReadTimeout(responseTimeout);
        this.client = RestClient.builder().baseUrl(baseUrl).requestFactory(requests)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken).build();
    }

    @Override
    public List<PushResult> send(List<AppPush> pushes) {
        try {
            JsonNode tickets = post("/--/api/v2/push/send", pushes.stream().map(ExpoAppPushSender::message).toList());
            if (tickets.size() != pushes.size()) {
                return all(pushes, PushResult.retry("알 수 없는 응답"));
            }
            return IntStream.range(0, pushes.size()).mapToObj(i -> result(tickets.get(i))).toList();
        } catch (RestClientResponseException e) {
            String status = String.valueOf(e.getStatusCode().value());
            boolean temporary = e.getStatusCode().is5xxServerError() || e.getStatusCode().value() == 429;
            return all(pushes, temporary ? PushResult.retry(status) : PushResult.rejected(status));
        } catch (RestClientException | JacksonException e) {
            return all(pushes, PushResult.retry(e.getClass().getSimpleName()));
        }
    }

    @Override
    public Map<String, PushResult> findReceipts(List<String> ticketIds) {
        try {
            JsonNode found = post("/--/api/v2/push/getReceipts", new Tickets(ticketIds));
            Map<String, PushResult> receipts = new HashMap<>();
            found.properties().forEach(receipt -> receipts.put(receipt.getKey(), result(receipt.getValue())));
            return receipts;
        } catch (RestClientException | JacksonException e) {
            return Map.of();
        }
    }

    private JsonNode post(String path, Object body) {
        String response = client.post().uri(path).contentType(MediaType.APPLICATION_JSON).body(body)
                .retrieve().body(String.class);
        return JsonMapper.shared().readTree(response == null ? "" : response).path("data");
    }

    private static Message message(AppPush push) {
        PushContent content = push.content();
        return new Message(push.token(), content.title(), content.body(),
                new Data(content.notificationId(), content.path()));
    }

    private static PushResult result(JsonNode answer) {
        if (answer.path("status").asString("").equals("ok")) {
            return PushResult.sent(answer.path("id").asString(null));
        }
        // message에는 토큰이 들어 있을 수 있어 정해진 이름인 오류 코드만 씀
        String error = answer.at("/details/error").asString("");
        return switch (error) {
            case "DeviceNotRegistered" -> PushResult.gone(error);
            case "MessageRateExceeded" -> PushResult.retry(error);
            case "MessageTooBig", "MismatchSenderId", "InvalidCredentials" -> PushResult.rejected(error);
            default -> PushResult.rejected("알 수 없는 오류");
        };
    }

    private static List<PushResult> all(List<AppPush> pushes, PushResult result) {
        return Collections.nCopies(pushes.size(), result);
    }
}
