package com.gachibook.audit.purge;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.member.withdrawal.MemberPurgeJob;
import com.gachibook.program.ConfirmMode;
import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.support.AuditLogs;
import com.gachibook.support.BookingApiTestBase;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** 개인정보를 지운 기록과, 지운 뒤에 남는 것 (012 FR-004, FR-009, SC-003, data-model 3장, 6장) */
class PurgeLogTest extends BookingApiTestBase {

    private static final String[] ALWAYS = {"이름", "이메일", "연락처", "비밀번호"};

    @Autowired
    MemberPurgeJob job;

    private AuditLogs logs;

    @BeforeEach
    void logs() {
        logs = new AuditLogs(jdbc);
        // 회원 번호가 같은 다른 테스트의 기록을 비움
        logs.clear();
    }

    @Test
    void 손님만인_회원은_실제로_지운_항목만_남는다() throws Exception {
        long id = withdrawnMember(EMAIL).getId();
        time.advance(Duration.ofDays(7).minusSeconds(1));
        job.run();
        assertThat(itemsOf(id)).isEmpty();

        time.advance(Duration.ofSeconds(1));
        job.run();
        // 이미 지운 회원은 다시 남기지 않음
        job.run();

        assertThat(itemsOf(id)).containsExactly(List.of(ALWAYS));
        assertThat(jdbc.sql("""
                select concat_ws(' ', reason, processed_by, created_at = ?::timestamptz) from purge_log
                 where member_id = ?""").param(time.instant().toString()).param(id).query(String.class).list())
                .containsExactly("회원 탈퇴 시스템 t");
    }

    @Test
    void 호스트는_지운_항목이_모두_남는다() throws Exception {
        long id = hostWithEverything();

        withdrawAndPurge(id);

        assertThat(itemsOf(id)).containsExactly(List.of("이름", "이메일", "연락처", "비밀번호", "로그인 기록과 알림 기기",
                "약관 동의 기록", "호스트 프로필", "입점·활동명 심사", "활동 정지 이력", "프로그램", "예약의 사유 글",
                "알림과 알림 설정", "일정 안내", "작업 기록의 사유와 전후 값"));
    }

    @Test
    void 삭제_예정이_지난_이메일로_다시_가입해도_남는다() throws Exception {
        long id = withdrawnMember(EMAIL).getId();
        time.advance(Duration.ofDays(7));

        App app = new App();
        expectCreated(signUp(app, signupForm(EMAIL, verifiedToken(app, EMAIL))));

        assertThat(itemsOf(id)).containsExactly(List.of(ALWAYS));
        assertThat(itemsOf(memberId(EMAIL))).isEmpty();
    }

    @Test
    void 지운_회원의_정보는_기록과_목록_어디에도_없다() throws Exception {
        long id = hostWithEverything();
        Staff staff = staff(Role.OPERATIONS);
        long program = published(again(EMAIL), with(fullForm(), "title", "접시 만들기"));
        expectNull(hide(staff, program, "남궁지움 님의 사진이 규정에 맞지 않음"));
        expectOk(staff.get(HOSTS + "/" + id));
        expectOk(staff.get("/api/admin/members/" + id));
        expectOk(staff.get("/api/admin/members?name=" + encoded("남궁지움") + "&email=" + EMAIL));
        expectOk(staff.get("/api/admin/bookings?guestPhone=010-9876-5432&activityName=" + encoded("남궁공방")));

        withdrawAndPurge(id);

        String rows = String.join("\n", jdbc.sql("""
                select a::text from audit_log a union all select a::text from access_log a
                union all select a::text from purge_log a union all select a::text from audit_check a""")
                .query(String.class).list());
        Staff root = staff(Role.SUPER_ADMIN);
        for (String list : List.of("audit-logs", "access-logs", "purge-logs")) {
            HttpResponse<String> response = root.get("/api/admin/" + list + "?size=50");
            assertThat(expectOk(response).get("items")).as(list).isNotEmpty();
            rows += "\n" + response.body();
        }
        assertThat(rows).doesNotContain("남궁", EMAIL, "9876", "문의에 답하지 않음");
        // 운영자, 시각, 종류, 번호는 남음
        assertThat(logs.actionsOf(staff.id())).singleElement().satisfies(log -> {
            assertThat(log.action()).isEqualTo("PROGRAM_HIDDEN");
            assertThat(log.operatorName()).isEqualTo("김운영");
            assertThat(log.targetId()).isEqualTo(program);
            assertThat(log.memberId()).isEqualTo(id);
            assertThat(log.reason()).isNull();
            assertThat(log.changes()).isNull();
        });
        assertThat(logs.accessesOf(staff.id())).hasSize(4);
    }

    // FR-006
    @Test
    void 남기지_못하면_지우지_않고_다음_번에_다시_한다() throws Exception {
        long id = hostWithEverything();
        endSuspension();
        time.advance(Duration.ofMinutes(1));
        dueNow(id);

        logs.whileFailing("purge_log", job::run);

        assertThat(jdbc.sql("select status || name from member where id = ?").param(id).query(String.class).single())
                .isEqualTo("WITHDRAWING남궁지움");
        assertThat(jdbc.sql("select count(*) from audit_log where member_id = ? and reason is not null").param(id)
                .query(Integer.class).single()).isPositive();
        assertThat(count("host")).isEqualTo(1);

        job.run();
        assertThat(itemsOf(id)).hasSize(1);
        assertThat(jdbc.sql("select status from member where id = ?").param(id).query(String.class).single())
                .isEqualTo("DELETED");
    }

    /** 지울 것이 종류마다 하나씩 있는 호스트. 이름은 남궁지움, 활동명은 남궁공방이다 */
    private long hostWithEverything() throws Exception {
        App app = new App();
        Map<String, Object> form = signupForm(EMAIL, verifiedToken(app, EMAIL));
        form.put("name", "남궁지움");
        form.put("phone", "010-9876-5432");
        expectCreated(signUp(app, form));
        approved(applied(app, "남궁공방"));
        long program = published(app, singleForm(ConfirmMode.APPROVAL));
        ProgramSchedule schedule = newSchedule(program, DAY.multipliedBy(9));
        newMember(GUEST);
        expectOk(process(app, requestedBooking(GUEST, schedule, 1), "rejection", "남궁지움이 쓴 사유"));
        long id = memberId(EMAIL);
        jdbc.sql("""
                insert into schedule_announcement (schedule_id, host_member_id, content, recipient_count, created_at)
                values (?, ?, '남궁지움입니다', 1, now())""").param(schedule.getId()).param(id).update();
        approved(nameRequested(app, "남궁새공방"));
        suspended(EMAIL);
        endSuspension();
        return id;
    }

    private void endSuspension() throws Exception {
        if (jdbc.sql("select status from host").query(String.class).single().equals("SUSPENDED")) {
            expectNull(release(staff(Role.OPERATIONS), memberId(EMAIL)));
        }
    }

    // 탈퇴는 로그인을 끝내므로, 남은 로그인 기록까지 보려면 탈퇴 유예로 바로 바꿈
    private void dueNow(long id) {
        jdbc.sql("""
                insert into member_session (id, member_id, kind, refresh_token_hash, session_epoch, created_at,
                                            last_used_at)
                values (?, ?, 'APP', ?, 0, now(), now())""").param(UUID.randomUUID()).param(id)
                .param(UUID.randomUUID().toString().getBytes()).update();
        jdbc.sql("""
                update member set status = 'WITHDRAWING', withdrawn_at = ?::timestamptz,
                                  deletion_scheduled_at = ?::timestamptz where id = ?""")
                .params(time.instant().toString(), time.instant().toString(), id).update();
    }

    private void withdrawAndPurge(long id) {
        dueNow(id);
        job.run();
        assertThat(jdbc.sql("select status from member where id = ?").param(id).query(String.class).single())
                .isEqualTo("DELETED");
    }

    private List<List<String>> itemsOf(long memberId) {
        return jdbc.sql("""
                select array(select jsonb_array_elements_text(items)) as names from purge_log
                 where member_id = ? order by id""").param(memberId)
                .query((row, number) -> List.of((String[]) row.getArray("names").getArray())).list();
    }

    private static String encoded(String value) {
        return java.net.URLEncoder.encode(value, java.nio.charset.StandardCharsets.UTF_8);
    }
}
