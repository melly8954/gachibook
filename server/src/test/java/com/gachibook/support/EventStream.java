package com.gachibook.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/** 서버가 보내는 이벤트를 읽는 연결 하나 */
public class EventStream implements AutoCloseable {

    /** 서버가 연결을 끊음 */
    public static final Event END = new Event("END", "");
    private static final long TIMEOUT_SECONDS = 15;

    /** @param name 이벤트 이름. 주석 줄이면 빈 문자열 */
    public record Event(String name, String data) {
    }

    private final HttpResponse<InputStream> response;
    private final BlockingQueue<Event> events = new LinkedBlockingQueue<>();

    public EventStream(HttpResponse<InputStream> response) {
        this.response = response;
        Thread.ofVirtual().start(this::read);
    }

    private void read() {
        try (var lines = new BufferedReader(new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {
            String name = "";
            StringBuilder data = new StringBuilder();
            for (String line = lines.readLine(); line != null; line = lines.readLine()) {
                if (line.startsWith("event:")) {
                    name = line.substring("event:".length()).strip();
                } else if (line.startsWith("data:")) {
                    data.append(line.substring("data:".length()));
                } else if (line.startsWith(":")) {
                    events.add(new Event("", ""));
                } else if (line.isEmpty() && !name.isEmpty()) {
                    events.add(new Event(name, data.toString()));
                    name = "";
                    data.setLength(0);
                }
            }
        } catch (IOException e) {
            // 서버가 끊은 것과 같게 다룸
        }
        events.add(END);
    }

    public HttpResponse<InputStream> response() {
        return response;
    }

    /** 다음 이벤트를 올 때까지 기다려 꺼냄 */
    public Event take() throws InterruptedException {
        Event event = events.poll(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        assertThat(event).as("이벤트가 오지 않음").isNotNull();
        return event;
    }

    /** 잠시 기다려도 아무것도 오지 않는지 확인 */
    public void expectNothing() throws InterruptedException {
        assertThat(events.poll(500, TimeUnit.MILLISECONDS)).isNull();
    }

    @Override
    public void close() {
        try {
            response.body().close();
        } catch (IOException e) {
            // 이미 끊긴 연결
        }
    }
}
