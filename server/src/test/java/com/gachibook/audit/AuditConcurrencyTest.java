package com.gachibook.audit;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.member.withdrawal.MemberPurgeJob;
import com.gachibook.support.AuditLogs;
import com.gachibook.support.ConcurrentRequests;
import com.gachibook.support.ProgramApiTestBase;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;

/** 함께 온 처리가 서로 막지 않고 기록이 처리와 같은 수인지 (008 research R2, 012 data-model 6장) */
class AuditConcurrencyTest extends ProgramApiTestBase {

    private static final int TIMES = 3;

    @Autowired
    MemberPurgeJob job;

    private AuditLogs logs;
    private Staff first;
    private Staff second;
    private long hostId;
    private long program;

    @BeforeEach
    void data() throws Exception {
        logs = new AuditLogs(jdbc);
        // 회원 번호가 같은 다른 테스트의 기록을 비움
        logs.clear();
        program = published(host(), fullForm());
        hostId = memberId(EMAIL);
        first = staff(Role.OPERATIONS);
        second = staff(Role.OPERATIONS);
    }

    @RepeatedTest(TIMES)
    void 정지와_비공개() throws Exception {
        List<HttpResponse<String>> results = ConcurrentRequests.together(List.of(
                () -> suspend(first, hostId, "사유"), () -> hide(second, program, "사유")));

        results.forEach(this::expectNull);
        assertThat(logs.onlyActionOf(first.id()).action()).isEqualTo("HOST_SUSPENDED");
        assertThat(logs.onlyActionOf(second.id()).action()).isEqualTo("PROGRAM_HIDDEN");
    }

    @RepeatedTest(TIMES)
    void 같은_호스트의_정지_두_번() throws Exception {
        List<Integer> statuses = statuses(() -> suspend(first, hostId, "사유"), () -> suspend(second, hostId, "사유"));

        assertThat(statuses).containsExactlyInAnyOrder(200, 409);
        assertThat(logs.actionsOf(first.id()).size() + logs.actionsOf(second.id()).size()).isEqualTo(1);
    }

    @RepeatedTest(TIMES)
    void 개인정보_삭제와_정지와_비공개() throws Exception {
        // 삭제 예정 시각의 앞뒤에서 겹침
        jdbc.sql("""
                update member set status = 'WITHDRAWING', withdrawn_at = ?::timestamptz,
                                  deletion_scheduled_at = ?::timestamptz where id = ?""")
                .params(time.instant().toString(), time.instant().plusSeconds(1).toString(), hostId).update();

        List<Integer> statuses = statuses(() -> suspend(first, hostId, "사유"), () -> hide(second, program, "사유"),
                () -> {
                    time.advance(Duration.ofSeconds(1));
                    job.run();
                    return null;
                });

        assertThat(statuses).allMatch(status -> status < 500);
        assertThat(logs.actionsOf(first.id())).hasSize(statuses.get(0) == 200 ? 1 : 0);
        assertThat(logs.actionsOf(second.id())).hasSize(statuses.get(1) == 200 ? 1 : 0);
        // 작업은 한 명의 실패를 삼키므로 지워졌는지로 확인
        assertThat(jdbc.sql("select status from member where id = ?").param(hostId).query(String.class).single())
                .isEqualTo("DELETED");
        assertThat(jdbc.sql("select count(*) from purge_log where member_id = ?").param(hostId).query(Integer.class)
                .single()).isEqualTo(1);
        assertThat(jdbc.sql("""
                select count(*) from audit_log where member_id = ? and (reason is not null or changes is not null)""")
                .param(hostId).query(Integer.class).single()).isZero();
    }

    @SafeVarargs
    private static List<Integer> statuses(Callable<HttpResponse<String>>... requests) throws Exception {
        return ConcurrentRequests.together(List.of(requests)).stream()
                .map(response -> response == null ? 200 : response.statusCode()).toList();
    }
}
