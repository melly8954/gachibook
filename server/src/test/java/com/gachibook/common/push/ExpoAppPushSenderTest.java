package com.gachibook.common.push;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.push.AppPushSender.AppPush;
import com.gachibook.common.push.PushResult.Status;
import com.gachibook.support.FakePushServer;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Import;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Expo로 보내는 앱 푸시 (009 research R7) */
class ExpoAppPushSenderTest {

    private static final PushProperties PROPERTIES = new PushProperties(new PushProperties.App("expo-key"), null);

    private FakePushServer server;

    @BeforeEach
    void start() throws IOException {
        server = new FakePushServer();
    }

    @AfterEach
    void stop() {
        server.close();
    }

    private ExpoAppPushSender sender(Duration timeout) {
        return new ExpoAppPushSender(PROPERTIES, server.url(), timeout);
    }

    private static AppPush push(int id) {
        return new AppPush("ExponentPushToken[t" + id + "]",
                new PushContent(id, "예약 확정", "예약이 확정됐어요.", "/bookings/" + id));
    }

    private static List<AppPush> pushes(int size) {
        return IntStream.rangeClosed(1, size).mapToObj(ExpoAppPushSenderTest::push).toList();
    }

    @Test
    void 백_건을_요청_하나로_보내고_순서대로_결과를_받는다() {
        server.answer(200, request -> JsonMapper.shared().writeValueAsString(Map.of("data",
                JsonMapper.shared().readTree(request.text()).valueStream()
                        .map(item -> Map.of("status", "ok", "id", "r" + item.at("/data/notificationId").asLong()))
                        .toList())));

        List<PushResult> results = sender(Duration.ofSeconds(5)).send(pushes(100));

        assertThat(results).hasSize(100).allMatch(result -> result.status() == Status.SENT);
        assertThat(results.get(41).ticketId()).isEqualTo("r42");
        assertThat(server.received()).hasSize(1);
        FakePushServer.Received request = server.received().getFirst();
        assertThat(request.request()).isEqualTo("POST /--/api/v2/push/send");
        assertThat(request.headers().getFirst("Authorization")).isEqualTo("Bearer expo-key");
        JsonNode first = JsonMapper.shared().readTree(request.text()).get(0);
        assertThat(first.get("to").asString()).isEqualTo("ExponentPushToken[t1]");
        assertThat(first.get("title").asString()).isEqualTo("예약 확정");
        assertThat(first.get("body").asString()).isEqualTo("예약이 확정됐어요.");
        assertThat(first.at("/data/notificationId").asLong()).isEqualTo(1);
        assertThat(first.at("/data/path").asString()).isEqualTo("/bookings/1");
    }

    @Test
    void 접수가_거절된_것만_실패다() {
        server.answer(200, request -> """
                {"data":[{"status":"ok","id":"r1"},
                 {"status":"error","message":"ExponentPushToken[t2]","details":{"error":"DeviceNotRegistered"}},
                 {"status":"error","message":"x","details":{"error":"MessageRateExceeded"}},
                 {"status":"error","message":"x","details":{"error":"MessageTooBig"}},
                 {"status":"error","message":"ExponentPushToken[t5]"}]}""");

        List<PushResult> results = sender(Duration.ofSeconds(5)).send(pushes(5));

        assertThat(results).extracting(PushResult::status)
                .containsExactly(Status.SENT, Status.GONE, Status.RETRY, Status.REJECTED, Status.REJECTED);
        assertThat(results.toString()).doesNotContain("ExponentPushToken");
    }

    @ParameterizedTest
    @ValueSource(ints = {429, 500, 503})
    void 바쁘거나_고장_난_서버면_모두_다시_보낸다(int status) {
        server.answer(status);

        assertThat(sender(Duration.ofSeconds(5)).send(pushes(2))).hasSize(2)
                .allMatch(result -> result.status() == Status.RETRY);
    }

    @ParameterizedTest
    @ValueSource(ints = {400, 401, 403})
    void 요청이_거절되면_다시_보내지_않는다(int status) {
        server.answer(status);

        assertThat(sender(Duration.ofSeconds(5)).send(pushes(2))).hasSize(2)
                .allMatch(result -> result.status() == Status.REJECTED);
    }

    @Test
    void 답이_늦거나_연결할_수_없거나_읽을_수_없으면_다시_보낸다() {
        server.answer(200, request -> "{\"data\":[]}");
        assertThat(sender(Duration.ofSeconds(5)).send(pushes(1)).getFirst().status()).isEqualTo(Status.RETRY);
        server.answer(200, request -> "<html>");
        assertThat(sender(Duration.ofSeconds(5)).send(pushes(1)).getFirst().status()).isEqualTo(Status.RETRY);
        server.hang();
        assertThat(sender(Duration.ofMillis(300)).send(pushes(1)).getFirst().status()).isEqualTo(Status.RETRY);
        ExpoAppPushSender sender = sender(Duration.ofSeconds(5));
        server.close();
        assertThat(sender.send(pushes(1)).getFirst().status()).isEqualTo(Status.RETRY);
        assertThat(ExpoAppPushSender.RESPONSE_TIMEOUT).isEqualTo(Duration.ofSeconds(10));
    }

    @Test
    void 도착한_결과를_접수_번호로_묻는다() {
        server.answer(200, request -> """
                {"data":{"r1":{"status":"ok"},
                 "r2":{"status":"error","message":"x","details":{"error":"DeviceNotRegistered"}},
                 "r3":{"status":"error","message":"x","details":{"error":"InvalidCredentials"}}}}""");

        Map<String, PushResult> receipts = sender(Duration.ofSeconds(5)).findReceipts(List.of("r1", "r2", "r3", "r4"));

        assertThat(receipts).containsOnlyKeys("r1", "r2", "r3");
        assertThat(receipts.get("r1").status()).isEqualTo(Status.SENT);
        assertThat(receipts.get("r2").status()).isEqualTo(Status.GONE);
        assertThat(receipts.get("r3").status()).isEqualTo(Status.REJECTED);
        FakePushServer.Received request = server.received().getFirst();
        assertThat(request.request()).isEqualTo("POST /--/api/v2/push/getReceipts");
        assertThat(request.headers().getFirst("Authorization")).isEqualTo("Bearer expo-key");
        assertThat(JsonMapper.shared().readTree(request.text()).get("ids").valueStream().map(JsonNode::asString))
                .containsExactly("r1", "r2", "r3", "r4");

        server.answer(500);
        assertThat(sender(Duration.ofSeconds(5)).findReceipts(List.of("r1"))).isEmpty();
    }

    @Test
    void 보내는_방법을_정하지_않으면_뜨지_않고_expo는_토큰이_있어야_뜬다() {
        ApplicationContextRunner contexts = new ApplicationContextRunner().withUserConfiguration(PushUser.class);

        contexts.run(context -> assertThat(context).hasFailed());
        contexts.withPropertyValues("gachibook.push.app.type=log")
                .run(context -> assertThat(context).hasSingleBean(LogAppPushSender.class));
        ApplicationContextRunner expo = contexts.withPropertyValues("gachibook.push.app.type=expo");
        expo.run(context -> assertThat(context).hasFailed());
        expo.withPropertyValues("gachibook.push.app.expo-access-token=k")
                .run(context -> assertThat(context).hasSingleBean(ExpoAppPushSender.class));
    }

    @Test
    void 문자열로_바꿔도_토큰과_문구가_없다() {
        assertThat(push(1) + PROPERTIES.toString()).doesNotContain("ExponentPushToken", "확정", "expo-key");
    }

    @Import({LogAppPushSender.class, ExpoAppPushSender.class})
    static class PushUser {

        PushUser(AppPushSender sender) {
            assertThat(sender).isNotNull();
        }
    }
}
