package com.gachibook.support;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/** 외부 푸시 서버를 대신하는 가짜. 받은 요청을 모으고 정한 대로 답한다 */
public class FakePushServer implements AutoCloseable {

    public record Received(String request, Headers headers, byte[] body) {

        public String text() {
            return new String(body, StandardCharsets.UTF_8);
        }
    }

    private final List<Received> received = new CopyOnWriteArrayList<>();
    private final CountDownLatch closed = new CountDownLatch(1);
    private final HttpServer server;
    // 서버의 요청 스레드가 읽는 값
    private volatile int status = 200;
    private volatile Function<Received, String> body = request -> "";
    private volatile String location;
    private volatile boolean hanging;

    public FakePushServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            Received request = new Received(exchange.getRequestMethod() + " " + exchange.getRequestURI(),
                    exchange.getRequestHeaders(), exchange.getRequestBody().readAllBytes());
            received.add(request);
            if (hanging) {
                awaitClose();
            }
            if (location != null) {
                exchange.getResponseHeaders().add("Location", location);
            }
            byte[] response = body.apply(request).getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, response.length == 0 ? -1 : response.length);
            if (response.length > 0) {
                exchange.getResponseBody().write(response);
            }
            exchange.close();
        });
        server.start();
    }

    public String url() {
        return "http://localhost:" + server.getAddress().getPort();
    }

    public List<Received> received() {
        return received;
    }

    public void answer(int status, Function<Received, String> body) {
        this.status = status;
        this.body = body;
    }

    public void answer(int status) {
        answer(status, request -> "");
    }

    /** 다른 주소로 옮기라고 답하는 상황 */
    public void redirectTo(String location) {
        this.location = location;
        answer(307);
    }

    /** 닫을 때까지 답하지 않는 상황 */
    public void hang() {
        hanging = true;
    }

    private void awaitClose() {
        try {
            closed.await(20, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public void close() {
        closed.countDown();
        server.stop(0);
    }
}
