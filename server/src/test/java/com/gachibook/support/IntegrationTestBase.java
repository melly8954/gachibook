package com.gachibook.support;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/** 서버 통합 테스트의 공통 기반. `test` 프로필과 내장 PostgreSQL, 가짜 메일, 가짜 푸시, 가짜 주소 검색을 켠다 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import({EmbeddedPostgresConfig.class, FakeMailSender.class, FakePushSender.class, FakeAddressSearch.class})
public abstract class IntegrationTestBase {
}
