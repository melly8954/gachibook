package com.gachibook.member.withdrawal;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.image.ImageCleanupJob;
import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.support.BookingApiTestBase;
import java.nio.file.Path;
import java.sql.Timestamp;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

class MemberPurgeJobTest extends BookingApiTestBase {

    @Autowired
    MemberPurgeJob job;

    @Autowired
    ImageCleanupJob imageCleanup;

    @Value("${gachibook.storage.local-dir}")
    Path files;

    @AfterEach
    void removeTrigger() {
        jdbc.sql("drop trigger if exists fail_purge on member").update();
        jdbc.sql("drop function if exists fail_purge").update();
    }

    // SC-001
    @Test
    void 칠_일이_지나면_개인정보가_어디에도_남지_않는다() throws Exception {
        Web web = new Web();
        Map<String, Object> form = signupForm(EMAIL, verifiedToken(web, EMAIL));
        form.put("name", "남궁지움");
        form.put("phone", "010-9876-5432");
        expectCreated(signUp(web, form));
        long id = expectOk(web.me()).get("id").asLong();
        resetToken(EMAIL);
        List<Path> photos = hostData(web, id);
        expectOk(withdraw(web));
        expectError(login(web, EMAIL, "Wrong-pass-1"), 422, "LOGIN_FAILED");

        time.advance(Duration.ofDays(7).minusSeconds(1));
        job.run();
        assertThat(found()).isNotEmpty();
        // 호스트가 쓴 거절 사유는 손님의 알림에, 손님으로서 쓴 취소 사유는 호스트의 알림에 있음 (009 data-model 7장)
        assertThat(jdbc.sql("select count(*) from notification where detail like '%남궁지움%' and booking_id is not null")
                .query(Integer.class).single()).isEqualTo(2);
        assertThat(count("terms_consent")).isEqualTo(2);

        time.advance(Duration.ofSeconds(1));
        job.run();
        assertThat(found()).isEmpty();
        assertThat(jdbc.sql("select id from member where status = 'DELETED' and deleted_at is not null")
                .query(Long.class).list()).containsExactly(id);
        for (String table : List.of("member_session", "password_reset", "terms_consent", "login_failure", "host",
                "host_review", "host_name", "host_suspension", "program_image")) {
            assertThat(count(table)).as(table).isZero();
        }
        assertThat(jdbc.sql("select count(*) from notification where member_id = ?").param(id).query(Integer.class)
                .single()).isZero();
        // 예약을 받은 프로그램과 그 일정만 남음 (006 research R9)
        assertThat(count("program")).isEqualTo(1);
        assertThat(count("program_schedule")).isEqualTo(1);
        assertThat(count("booking")).isEqualTo(2);
        imageCleanup.run();
        assertThat(jdbc.sql("select count(*) from stored_image where uploader_type = 'MEMBER' and uploader_id = ?")
                .param(id).query(Integer.class).single()).isZero();
        assertThat(photos).allSatisfy(photo -> assertThat(photo).doesNotExist());
    }

    // 006 research R9
    @Test
    void 프로그램_데이터는_탈퇴한_호스트의_것만_지운다() throws Exception {
        App leaving = host();
        long image = uploaded(leaving, "PROGRAM");
        Path photo = file(image);
        long unattached = uploaded(leaving, "PROGRAM");
        newSchedule(created(leaving, with(titleOnly(), "imageIds", List.of(image))), Duration.ofDays(1));
        App other = approvedHost("b@example.com", "나무와손");
        long othersImage = uploaded(other, "PROGRAM");
        long others = created(other, with(titleOnly(), "imageIds", List.of(othersImage)));
        newSchedule(others, Duration.ofDays(1));
        expectOk(withdraw(leaving));
        time.advance(Duration.ofDays(7));
        // 올린 지 24시간이 지나지 않은 사진도 지울 표시로 바로 지워짐
        jdbc.sql("update stored_image set created_at = ? where id in (?, ?)").param(Timestamp.from(time.instant()))
                .param(image).param(unattached).update();

        job.run();
        imageCleanup.run();

        assertThat(jdbc.sql("select id from program").query(Long.class).list()).containsExactly(others);
        for (String table : List.of("program_image", "program_schedule", "schedule_session")) {
            assertThat(count(table)).as(table).isEqualTo(1);
        }
        assertThat(jdbc.sql("select id from stored_image where id in (?, ?, ?)").param(image).param(unattached)
                .param(othersImage).query(Long.class).list()).containsExactly(othersImage);
        assertThat(photo).doesNotExist();
        assertThat(file(othersImage)).exists();
    }

    // 005 FR-008: 반려된 신청, 승인된 호스트, 활동명 변경, 정지 이력, 프로필 사진. 006 FR-010: 프로그램, 일정, 사진.
    // 사진의 위치를 돌려줌
    private List<Path> hostData(Web web, long id) throws Exception {
        Map<String, Object> form = businessForm("남궁지움 공방");
        form.put("phone", "010-9876-5432");
        form.put("businessName", "남궁지움 상회");
        expectCreated(web.post(APPLICATION, body(form)));
        rejected(lastReview(), "남궁지움 님, 소개를 더 적어 주세요.");
        expectCreated(web.post(APPLICATION, body(form)));
        approved(lastReview());
        App app = new App();
        expectOk(login(app, EMAIL, PASSWORD));
        long image = uploaded(app, "PROFILE");
        setProfileImage(app, image);
        nameRequested(app, "남궁지움 새 공방");
        long programImage = uploaded(app, "PROGRAM");
        programData(app, programImage);
        expectNull(suspend(staff(Role.OPERATIONS), id, "남궁지움 님이 문의에 답하지 않음"));
        List<Path> photos = List.of(file(image), file(programImage));
        assertThat(photos).allSatisfy(photo -> assertThat(photo).exists());
        return photos;
    }

    // 공개했던 프로그램과 취소한 일정, 삭제 표시된 프로그램
    private void programData(App app, long image) throws Exception {
        Map<String, Object> form = with(fullForm(), "imageIds", List.of(image));
        for (String field : List.of("title", "intro", "detailAddress", "inclusions", "materials")) {
            form.put(field, "남궁지움 " + field);
        }
        long program = published(app, form);
        long schedule = newSchedule(program, Duration.ofDays(1), Duration.ofDays(2)).getId();
        expectOk(cancelSchedule(app, program, schedule, "남궁지움의 사정", 0));
        long deleted = published(app, form);
        expectOk(unpublish(app, deleted));
        expectNull(delete(app, deleted));
        bookingData(app, form);
    }

    // 손님으로 한 예약과 호스트로 받은 예약의 사유 글. 예약을 받은 프로그램의 제목은 남으므로 이름을 넣지 않음
    private void bookingData(App app, Map<String, Object> form) throws Exception {
        long booked = published(app, with(form, "title", "4주 도자기 정규반"));
        ProgramSchedule schedule = newSchedule(booked, Duration.ofDays(3), Duration.ofDays(4));
        newMember(GUEST);
        expectOk(process(app, requestedBooking(GUEST, schedule, 1), "rejection", "남궁지움이 쓴 사유"));
        long own = requestedBooking(EMAIL, schedule, 1);
        expectOk(cancel(app, own, Map.of("reasonCode", "OTHER", "reasonText", "남궁지움의 사정")));
        expectOk(unpublish(app, booked));
    }

    private Path file(long image) {
        return files.resolve(jdbc.sql("select storage_key from stored_image where id = ?").param(image)
                .query(String.class).single());
    }

    private long lastReview() {
        return jdbc.sql("select max(id) from host_review").query(Long.class).single();
    }

    // 다른 spec이 더하는 테이블도 걸리게 DB의 목록에서 읽음
    private List<String> found() {
        List<String> places = new ArrayList<>();
        List<Map<String, Object>> columns = jdbc.sql("""
                select c.table_name, c.column_name from information_schema.columns c
                  join information_schema.tables t using (table_schema, table_name)
                 where c.table_schema = 'public' and t.table_type = 'BASE TABLE'
                   and c.data_type in ('character varying', 'text', 'character', 'json', 'jsonb', 'ARRAY')""")
                .query().listOfRows();
        assertThat(columns).hasSizeGreaterThan(10);
        for (Map<String, Object> column : columns) {
            String sql = "select count(*) from \"%s\" where \"%s\"::text ~ :values".formatted(
                    column.get("table_name"), column.get("column_name"));
            if (jdbc.sql(sql).param("values", "gachi@example\\.com|남궁지움|01098765432|010-9876-5432|1234567890")
                    .query(Integer.class).single() > 0) {
                places.add(column.toString());
            }
        }
        return places;
    }

    @Test
    void 한_명이_실패해도_나머지는_지우고_다음_번에_다시_한다() throws Exception {
        long failing = withdrawnMember("a@example.com").getId();
        long other = withdrawnMember("b@example.com").getId();
        time.advance(Duration.ofDays(7));
        jdbc.sql("""
                create function fail_purge() returns trigger language plpgsql as $$
                begin raise exception '시험용 실패 %', old.email; end $$""").update();
        jdbc.sql("""
                create trigger fail_purge before update on member for each row
                when (new.status = 'DELETED' and old.id = """ + failing + ") execute function fail_purge()").update();

        job.run();
        assertThat(status(failing)).isEqualTo("WITHDRAWING");
        assertThat(status(other)).isEqualTo("DELETED");

        jdbc.sql("drop trigger fail_purge on member").update();
        job.run();
        assertThat(status(failing)).isEqualTo("DELETED");
    }

    @Test
    void 기한이_지난_기록을_지우고_남은_것은_둔다() throws Exception {
        newMember(EMAIL);
        Web web = new Web();
        Web remembered = new Web();
        App app = new App();
        expectOk(login(web, EMAIL, PASSWORD));
        expectOk(login(remembered, EMAIL, PASSWORD, true));
        expectOk(login(app, EMAIL, PASSWORD));
        expectOk(requestCode(web, "code@example.com"));
        mails.take();
        verifiedToken(web, "verified@example.com");
        resetToken(EMAIL);
        expectError(login(web, "none@example.com", "Wrong-pass-1"), 422, "LOGIN_FAILED");

        job.run();
        expectCounts(3, 2, 1, 3, 1);

        time.advance(Duration.ofMinutes(10));
        job.run();
        // 확인하지 않은 코드만 끝남
        expectCounts(3, 1, 1, 3, 1);

        time.advance(Duration.ofMinutes(20));
        job.run();
        expectCounts(3, 0, 0, 3, 1);

        time.advance(Duration.ofMinutes(30));
        job.run();
        expectCounts(3, 0, 0, 0, 1);

        time.advance(Duration.ofHours(23));
        job.run();
        expectCounts(2, 0, 0, 0, 0);

        time.advance(Duration.ofDays(13));
        job.run();
        expectCounts(1, 0, 0, 0, 0);
        expectOk(app.refresh());
    }

    private void expectCounts(int sessions, int verifications, int resets, int mailLimits, int failures) {
        assertThat(List.of(count("member_session"), count("email_verification"), count("password_reset"),
                count("mail_send_limit"), count("login_failure")))
                .containsExactly(sessions, verifications, resets, mailLimits, failures);
    }

    @Test
    void 세대_번호가_다른_로그인_기록도_지운다() throws Exception {
        newMember(EMAIL);
        expectOk(login(new App(), EMAIL, PASSWORD));
        jdbc.sql("update member set session_epoch = session_epoch + 1").update();
        App current = new App();
        expectOk(login(current, EMAIL, PASSWORD));

        job.run();

        assertThat(count("member_session")).isEqualTo(1);
        expectOk(current.me());
    }

    @Test
    void 다른_요청이_잠근_기록은_기다리지_않고_건너뛴다() throws Exception {
        expectOk(requestCode(new Web(), EMAIL));
        time.advance(Duration.ofHours(1));
        try (var connection = dataSource.getConnection(); var statement = connection.createStatement()) {
            connection.setAutoCommit(false);
            statement.execute("select * from email_verification for update");
            job.run();
            assertThat(count("email_verification")).isEqualTo(1);
            connection.rollback();
        }

        job.run();
        assertThat(count("email_verification")).isZero();
    }

    private String status(long id) {
        return jdbc.sql("select status from member where id = ?").param(id).query(String.class).single();
    }
}
