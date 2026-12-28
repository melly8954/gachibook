package com.gachibook.audit.job;

import java.util.List;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 보관 기간이 지난 운영 기록의 삭제 (012 FR-008, research R4)
 *
 * <p>DB의 삭제 규칙(data-model 5장)과 같은 식으로 고른다. 서버 시계로 고르면 둘이 조금만 달라도 묶음 전체가 거절된다.
 */
@Component
public class AuditCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(AuditCleanupJob.class);
    private static final int BATCH_SIZE = 1000;
    private static final String ONE_YEAR = "created_at < now() - interval '1 year'";

    private record Expired(String table, String condition) {
    }

    private static final List<Expired> TARGETS = List.of(
            // 운영자 계정의 처리는 3년 동안 둠
            new Expired("audit_log",
                    ONE_YEAR + " and (target_type <> 'OPERATOR' or created_at < now() - interval '3 years')"),
            new Expired("access_log", ONE_YEAR), new Expired("purge_log", ONE_YEAR),
            new Expired("audit_check", ONE_YEAR));

    private final JdbcClient jdbc;

    public AuditCleanupJob(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** 나눠서 모두 지우기. 한 테이블이 실패해도 나머지는 계속하고, 실패한 것은 다음 번에 다시 한다 */
    @Scheduled(cron = "${gachibook.audit.cleanup-cron}", zone = "Asia/Seoul")
    @SchedulerLock(name = "audit-cleanup", lockAtMostFor = "PT30M", lockAtLeastFor = "PT1M")
    public void run() {
        for (Expired target : TARGETS) {
            try {
                deleteAll(target);
            } catch (RuntimeException e) {
                // DB 오류의 문장에는 개인정보가 들어 있을 수 있어 종류만 남김 (012 FR-005)
                log.error("운영 기록 {} 정리 실패: {}", target.table(), e.getClass().getName());
            }
        }
    }

    // 문장마다 커밋되어 오래 잠그지 않음
    private void deleteAll(Expired target) {
        String sql = """
                delete from %1$s where id in (
                    select id from %1$s where %2$s order by created_at, id limit %3$d for update skip locked)"""
                .formatted(target.table(), target.condition(), BATCH_SIZE);
        int deleted;
        do {
            deleted = jdbc.sql(sql).update();
        } while (deleted == BATCH_SIZE);
    }
}
