package com.gachibook.e2e;

import com.gachibook.GachibookApplication;
import com.sun.net.httpserver.HttpServer;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/** 웹 e2e용 서버. Docker 없이 빈 내장 PostgreSQL을 띄우고 그 DB로 실제 서버를 시작한다 (002 T046) */
public final class E2eServer {

    private E2eServer() {
    }

    public static void main(String[] args) throws IOException, SQLException {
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
        recordLastMonth(postgres);
    }

    // 점검할 수 있는 지난달의 기록. 운영 코드에는 지난 시각으로 남기는 길이 없음 (012 T049)
    private static void recordLastMonth(EmbeddedPostgres postgres) throws SQLException {
        try (Connection connection = postgres.getPostgresDatabase().getConnection();
                Statement statement = connection.createStatement()) {
            statement.execute("""
                    insert into purge_log (member_id, items, reason, processed_by, created_at)
                    values (1, '["이름"]', '회원 탈퇴', '시스템',
                            (date_trunc('month', now() at time zone 'Asia/Seoul') - interval '1 day')
                                at time zone 'Asia/Seoul')""");
        }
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
