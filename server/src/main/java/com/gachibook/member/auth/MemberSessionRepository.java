package com.gachibook.member.auth;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface MemberSessionRepository extends JpaRepository<MemberSession, UUID> {

    Optional<MemberSession> findByRefreshTokenHash(byte[] refreshTokenHash);

    @Modifying
    @Query("update MemberSession s set s.lastUsedAt = :now where s.id = :id and s.lastUsedAt < :now")
    void recordUse(UUID id, Instant now);

    @Modifying
    @Query("delete from MemberSession s where s.refreshTokenHash = :refreshTokenHash")
    void deleteByRefreshTokenHash(byte[] refreshTokenHash);
}
