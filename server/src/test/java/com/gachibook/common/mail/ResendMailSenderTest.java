package com.gachibook.common.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Import;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class ResendMailSenderTest {

    private static final Mail MAIL = new Mail("gachi@example.com", "인증 코드", "코드는 123456이에요.");
    private static final MailProperties PROPERTIES = new MailProperties("test-key", "no-reply@gachibook.example");

    private final CountDownLatch finished = new CountDownLatch(1);
    private HttpServer server;
    private volatile int status = 200;
    private volatile boolean hang;
    private volatile String path;
    private volatile Headers headers;
    private volatile String body;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            path = exchange.getRequestMethod() + " " + exchange.getRequestURI();
            headers = exchange.getRequestHeaders();
            body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            if (hang) {
                await();
            }
            // Resend의 오류처럼 받는 사람을 응답에 되돌려 줌
            byte[] response = "{\"message\":\"gachi@example.com\"}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        finished.countDown();
        server.stop(0);
    }

    @Test
    void 문서의_형식대로_보낸다() {
        sender(Duration.ofSeconds(5)).send(MAIL);

        assertThat(path).isEqualTo("POST /emails");
        assertThat(headers.getFirst("Authorization")).isEqualTo("Bearer test-key");
        assertThat(headers.getFirst("Content-Type")).startsWith("application/json");
        JsonNode sent = JsonMapper.shared().readTree(body);
        assertThat(sent.propertyNames()).containsExactlyInAnyOrder("from", "to", "subject", "text");
        assertThat(sent.get("from").asString()).isEqualTo("no-reply@gachibook.example");
        assertThat(sent.get("to").valueStream().map(JsonNode::asString)).containsExactly("gachi@example.com");
        assertThat(sent.get("subject").asString()).isEqualTo("인증 코드");
        assertThat(sent.get("text").asString()).isEqualTo("코드는 123456이에요.");
    }

    @ParameterizedTest
    @ValueSource(ints = {403, 422, 429, 500, 503})
    void 오류_응답은_실패이고_예외에_받는_사람과_본문이_없다(int code) {
        status = code;

        expectFailure(sender(Duration.ofSeconds(5)));
    }

    @Test
    void 정한_시간_안에_응답이_없으면_실패다() {
        hang = true;

        expectFailure(sender(Duration.ofMillis(300)));
        assertThat(ResendMailSender.RESPONSE_TIMEOUT).isEqualTo(Duration.ofSeconds(10));
    }

    @Test
    void 연결하지_못해도_실패다() {
        ResendMailSender sender = sender(Duration.ofSeconds(5));
        server.stop(0);

        expectFailure(sender);
    }

    @Test
    void 메일을_문자열로_바꿔도_내용이_없다() {
        assertThat(MAIL.toString()).doesNotContain("gachi@example.com", "123456");
        assertThat(PROPERTIES.toString()).doesNotContain("test-key");
    }

    @Test
    void 보내는_방법을_정하지_않으면_서버가_뜨지_않는다() {
        contexts().run(context -> assertThat(context).hasFailed());
        contexts().withPropertyValues("gachibook.mail.type=log")
                .run(context -> assertThat(context).hasSingleBean(LogMailSender.class));
    }

    @Test
    void Resend는_키와_보내는_주소가_모두_있어야_뜬다() {
        ApplicationContextRunner resend = contexts().withPropertyValues("gachibook.mail.type=resend");

        resend.run(context -> assertThat(context).hasFailed());
        resend.withPropertyValues("gachibook.mail.resend-api-key=k").run(context -> assertThat(context).hasFailed());
        resend.withPropertyValues("gachibook.mail.from=a@b.example").run(context -> assertThat(context).hasFailed());
        resend.withPropertyValues("gachibook.mail.resend-api-key=k", "gachibook.mail.from=a@b.example")
                .run(context -> assertThat(context).hasSingleBean(ResendMailSender.class));
    }

    private ResendMailSender sender(Duration responseTimeout) {
        return new ResendMailSender(PROPERTIES, "http://localhost:" + server.getAddress().getPort(), responseTimeout);
    }

    private static void expectFailure(MailSender sender) {
        Throwable failure = catchThrowable(() -> sender.send(MAIL));

        assertThat(failure).isInstanceOf(MailSendException.class);
        StringWriter logged = new StringWriter();
        failure.printStackTrace(new PrintWriter(logged));
        assertThat(logged.toString()).doesNotContain("gachi@example.com", "123456", "test-key");
    }

    private void await() {
        try {
            finished.await(20, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static ApplicationContextRunner contexts() {
        return new ApplicationContextRunner().withUserConfiguration(MailUser.class);
    }

    /** 메일을 쓰는 서비스를 대신하는 빈 */
    @Import({LogMailSender.class, ResendMailSender.class})
    static class MailUser {

        MailUser(MailSender sender) {
            assertThat(sender).isNotNull();
        }
    }
}
