package com.gachibook.common.login;

import com.gachibook.common.security.PrincipalType;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 연속 로그인 실패 제한 (002 research R6)
 *
 * <p>비밀번호나 코드를 확인하기 전에 {@link #begin}을 부르고, 틀리면 {@link #recordFailure}, 로그인을 마치면 {@link #clear}를
 * 같은 트랜잭션에서 부른다. 그 트랜잭션은 {@link LoginRejectedException}에 되돌아가지 않아야 한다.
 */
@Component
@Transactional(propagation = Propagation.MANDATORY, noRollbackFor = LoginRejectedException.class)
public class LoginFailureLimiter {

    private static final int MAX_FAILURES = 5;
    private static final Duration BLOCK_TIME = Duration.ofMinutes(10);
    private static final Duration FORGET_AFTER = Duration.ofHours(24);

    private record Failures(OffsetDateTime lastFailedAt, OffsetDateTime blockedUntil) {
    }

    private final JdbcClient jdbc;
    private final Clock clock;

    public LoginFailureLimiter(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    /** 시도 시작. 막힌 이메일이면 거절하고, 아니면 이 트랜잭션이 끝날 때까지 같은 이메일의 다른 시도를 기다리게 한다 */
    public void begin(PrincipalType type, String email) {
        Instant now = clock.instant();
        // 행을 만들고 따로 잠그면 그 사이에 정리 작업이 지울 수 있어 한 문장으로 만들거나 잠금
        Failures failures = jdbc.sql("""
                insert into login_failure (principal_type, email, failure_count, last_failed_at)
                values (:type, :email, 0, :now)
                on conflict (principal_type, email) do update set failure_count = login_failure.failure_count
                returning last_failed_at, blocked_until""")
                .param("type", type.name()).param("email", email).param("now", utc(now))
                .query(Failures.class).single();
        if (failures.blockedUntil() != null) {
            Duration left = Duration.between(now, failures.blockedUntil().toInstant());
            if (left.isPositive()) {
                throw LoginRejectedException.blocked(left.plusSeconds(1).minusNanos(1).toSeconds());
            }
        }
        if (failures.blockedUntil() != null || !now.isBefore(failures.lastFailedAt().toInstant().plus(FORGET_AFTER))) {
            jdbc.sql("""
                    update login_failure set failure_count = 0, blocked_until = null
                     where principal_type = :type and email = :email""")
                    .param("type", type.name()).param("email", email).update();
        }
    }

    /** 실패 기록. 정한 횟수가 되면 다음 시도부터 막는다 */
    public void recordFailure(PrincipalType type, String email) {
        Instant now = clock.instant();
        jdbc.sql("""
                update login_failure
                   set failure_count = failure_count + 1, last_failed_at = :now,
                       blocked_until = case when failure_count + 1 >= :max then cast(:until as timestamptz) end
                 where principal_type = :type and email = :email""")
                .param("now", utc(now)).param("max", MAX_FAILURES).param("until", utc(now.plus(BLOCK_TIME)))
                .param("type", type.name()).param("email", email).update();
    }

    /** 성공해 0부터 다시 셈 */
    public void clear(PrincipalType type, String email) {
        jdbc.sql("delete from login_failure where principal_type = :type and email = :email")
                .param("type", type.name()).param("email", email).update();
    }

    /** 오래된 기록 정리. 로그인 처리와 다른 트랜잭션에서, 다른 요청이 쓰는 행은 건너뛴다 (002 research R10) */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void deleteOld() {
        jdbc.sql("""
                delete from login_failure where (principal_type, email) in (
                    select principal_type, email from login_failure where last_failed_at <= :before
                       for update skip locked)""")
                .param("before", utc(clock.instant().minus(FORGET_AFTER))).update();
    }

    // PostgreSQL 드라이버가 Instant를 받지 않음
    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
