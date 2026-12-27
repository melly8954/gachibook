package com.gachibook.e2e;

import com.gachibook.GachibookApplication;
import com.sun.net.httpserver.HttpServer;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;

/** 웹 e2e용 서버. Docker 없이 빈 내장 PostgreSQL을 띄우고 그 DB로 실제 서버를 시작한다 (002 T046) */
public final class E2eServer {

    private E2eServer() {
    }

    public static void main(String[] args) throws IOException {
        EmbeddedPostgres postgres = EmbeddedPostgres.builder()
                // Windows 로캘이 한국어면 initdb의 기본 인코딩이 달라지므로 고정
                .setLocaleConfig("locale", "C")
                .setLocaleConfig("encoding", "UTF8")
                .start();
        System.setProperty("spring.datasource.url", postgres.getJdbcUrl("postgres", "postgres"));
        System.setProperty("spring.datasource.username", "postgres");
        System.setProperty("spring.datasource.password", "postgres");
        // 실제 인증 코드와 링크로 확인하도록 개발 PC의 고정 코드를 끔 (001 research R16)
        System.setProperty("gachibook.login.fixed-code", "");
        // 승인키와 외부 서비스 없이 돌도록 코드에 넣어 둔 주소에서 찾음 (006 research R7)
        System.setProperty("gachibook.address.type", "sample");
        // 개발 PC에서 실제 발송을 켜 두었어도 e2e는 푸시를 보내지 않음 (009 T023)
        System.setProperty("gachibook.push.app.type", "log");
        System.setProperty("gachibook.push.web.type", "log");
        stopOnRequest(Integer.parseInt(System.getenv("E2E_STOP_PORT")));
        GachibookApplication.main(args);
    }

    // 프로세스가 강제로 끝나면 DB가 남으므로, 스스로 끝나며 DB까지 정리하게 하는 입구
    private static void stopOnRequest(int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
        server.createContext("/stop", exchange -> {
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
            new Thread(() -> System.exit(0)).start();
        });
        server.start();
    }
}
