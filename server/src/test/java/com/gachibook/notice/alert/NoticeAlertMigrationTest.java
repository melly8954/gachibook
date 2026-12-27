package com.gachibook.notice.alert;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** 알림 열을 더할 때 이미 있던 공지 (010 data-model 1장, research R9) */
class NoticeAlertMigrationTest extends NoticeAlertTestBase {

    // 다른 테스트가 바꾼 데이터에 영향받지 않게 따로 만드는 스키마
    private static final String SCHEMA = "notice_alert_check";
    private static final String BEFORE = "16";

    private FluentConfiguration flyway() {
        return Flyway.configure().dataSource(dataSource).schemas(SCHEMA).locations("classpath:db/migration")
                .cleanDisabled(false);
    }

    @AfterEach
    void dropSchema() {
        flyway().load().clean();
    }

    private void insert(String title, boolean operational, String status, String publishAt) {
        jdbc.sql("insert into " + SCHEMA + ".notice (title, body, audience, pinned, operational, status, publish_at,"
                + " version, created_at, updated_at) values (?, '본문', 'ALL', false, ?, ?, " + publishAt
                + ", 0, now(), now())").param(title).param(operational).param(status).update();
    }

    @Test
    void 게시_예약이던_운영_안내만_게시_시각에_알린다() {
        flyway().load().clean();
        flyway().target(BEFORE).load().migrate();
        insert("게시된 안내", true, "PUBLISHED", "now() - interval '1 day'");
        insert("숨긴 안내", true, "HIDDEN", "now() - interval '1 day'");
        insert("작성 중 안내", true, "DRAFT", "null");
        insert("예약한 안내", true, "PUBLISHED", "now() + interval '1 day'");
        insert("예약한 이벤트", false, "PUBLISHED", "now() + interval '1 day'");

        flyway().load().migrate();

        // 작업은 기본 스키마에서 돌므로 결과를 옮겨 확인
        String columns = "title, body, audience, pinned, operational, status, publish_at, version, created_at,"
                + " updated_at, notify_due, notified_at";
        jdbc.sql("insert into notice (" + columns + ") select " + columns + " from " + SCHEMA + ".notice order by id")
                .update();
        newMember(GUEST);
        time.setTo(Instant.now());
        job.run();
        assertThat(count("notification")).isZero();
        time.advance(Duration.ofDays(1).plusMinutes(1));
        job.run();
        job.run();

        assertThat(notificationsOf(GUEST)).extracting(Saved::message)
                .containsExactly("예약한 안내 공지가 올라왔어요.");
    }
}
