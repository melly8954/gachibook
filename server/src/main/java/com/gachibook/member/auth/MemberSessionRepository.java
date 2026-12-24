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

    @Modifying
    @Query("""
            update MemberSession s set s.sessionEpoch = :next
             where s.id = :id and s.memberId = :memberId and s.sessionEpoch = :current""")
    int moveToEpoch(UUID id, long memberId, int current, int next);

    @Modifying
    @Query("delete from MemberSession s where s.memberId = :memberId and s.id <> :keptId")
    void deleteOthers(long memberId, UUID keptId);

    @Modifying
    @Query("delete from MemberSession s where s.memberId = :memberId")
    void deleteByMemberId(long memberId);

    // 유효 조건(004 data-model 2장)에 맞지 않는 기록. 다른 요청이 쓰는 행은 건너뜀
    @Modifying
    @Query(nativeQuery = true, value = """
            delete from member_session where id in (
                select s.id from member_session s join member m on m.id = s.member_id
                 where m.status <> 'ACTIVE' or s.session_epoch <> m.session_epoch
                    or (s.kind = 'WEB' and s.last_used_at <= :webBefore)
                    or (s.kind = 'WEB_REMEMBER' and s.last_used_at <= :rememberBefore)
                   for update of s skip locked)""")
    void deleteEnded(Instant webBefore, Instant rememberBefore);
}
