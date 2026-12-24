package com.gachibook.operator.auth;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface OperatorSessionRepository extends JpaRepository<OperatorSession, UUID> {

    Optional<OperatorSession> findByRefreshTokenHash(byte[] refreshTokenHash);

    @Modifying
    @Query("update OperatorSession s set s.lastUsedAt = :now where s.id = :id and s.lastUsedAt < :now")
    void recordUse(UUID id, Instant now);

    @Modifying
    @Query("delete from OperatorSession s where s.refreshTokenHash = :refreshTokenHash")
    void deleteByRefreshTokenHash(byte[] refreshTokenHash);

    // 다른 요청이 쓰는 행을 기다리지 않게 건너뜀 (002 research R10)
    @Modifying
    @Query(nativeQuery = true, value = """
            delete from operator_session where id in (
                select id from operator_session where expires_at <= :now for update skip locked)""")
    void deleteExpired(Instant now);
}
