package com.gachibook.support;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.io.IOException;
import javax.sql.DataSource;
import org.postgresql.ds.PGSimpleDataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

@TestConfiguration(proxyBeanMethods = false)
public class EmbeddedPostgresConfig {

    @Bean(destroyMethod = "close")
    EmbeddedPostgres embeddedPostgres() throws IOException {
        return EmbeddedPostgres.builder()
                // Windows 로캘이 한국어면 initdb의 기본 인코딩이 달라지므로 고정
                .setLocaleConfig("locale", "C")
                .setLocaleConfig("encoding", "UTF8")
                .start();
    }

    @Bean
    DataSource dataSource(EmbeddedPostgres postgres,
            // 연결을 직접 만들므로 실제 설정의 값을 읽어 넣음
            @Value("${spring.datasource.hikari.data-source-properties.logServerErrorDetail}") boolean errorDetail) {
        PGSimpleDataSource dataSource = (PGSimpleDataSource) postgres.getPostgresDatabase();
        dataSource.setLogServerErrorDetail(errorDetail);
        return dataSource;
    }
}
