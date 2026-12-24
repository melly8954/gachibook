package com.gachibook.common.scheduling;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.member.withdrawal.MemberPurgeJob;
import com.gachibook.support.MemberApiTestBase;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.config.ScheduledTaskHolder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;

/** 다른 테스트에서 끄는 예약 작업을 켜고, 등록되는지와 서버 여러 대의 잠금을 확인 (004 research R9) */
@TestPropertySource(properties = "gachibook.scheduling.enabled=true")
// 켜진 작업이 남아 다른 테스트의 데이터를 지우지 않게 함
@DirtiesContext
class SchedulingConfigTest extends MemberApiTestBase {

    @Autowired
    ScheduledTaskHolder scheduled;

    @Autowired
    MemberPurgeJob job;

    @AfterEach
    void removeLock() {
        jdbc.sql("delete from shedlock").update();
    }

    @Test
    void 등록된_작업은_잠금이_남은_동안_다시_돌지_않는다() throws Exception {
        assertThat(scheduled.getScheduledTasks()).extracting(Object::toString)
                .anyMatch(task -> task.contains("MemberPurgeJob.run"));
        jdbc.sql("delete from shedlock").update();

        job.run();
        assertThat(jdbc.sql("select name from shedlock").query(String.class).list()).containsExactly("member-purge");

        withdrawnMember(EMAIL);
        time.advance(Duration.ofDays(7));
        job.run();
        assertThat(status()).isEqualTo("WITHDRAWING");

        jdbc.sql("delete from shedlock").update();
        // ShedLock은 한 번 만든 행을 기억해 다시 넣지 않으므로 만료된 행으로 되돌림
        jdbc.sql("""
                insert into shedlock values ('member-purge', timezone('utc', now()) - interval '1 minute',
                                             timezone('utc', now()) - interval '1 hour', 'test')""").update();
        job.run();
        assertThat(status()).isEqualTo("DELETED");
    }

    private String status() {
        return jdbc.sql("select status from member").query(String.class).single();
    }
}
