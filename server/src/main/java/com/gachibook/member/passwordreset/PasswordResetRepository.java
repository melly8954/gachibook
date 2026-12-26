package com.gachibook.member.passwordreset;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface PasswordResetRepository extends JpaRepository<PasswordReset, Long> {

    /** 새 링크 저장. 이전 링크는 쓸 수 없게 된다 */
    @Modifying
    @Query(nativeQuery = true, value = """
            insert into password_reset (member_id, token_hash, expires_at) values (:memberId, :tokenHash, :expiresAt)
            on conflict (member_id) do update set token_hash = excluded.token_hash, expires_at = excluded.expires_at""")
    void replace(long memberId, byte[] tokenHash, Instant expiresAt);

    /** 아직 쓸 수 있는 링크의 회원 */
    @Query("select r.memberId from PasswordReset r where r.tokenHash = :tokenHash and r.expiresAt > :now")
    Optional<Long> findMemberId(byte[] tokenHash, Instant now);

    /**
     * 링크 쓰기
     *
     * @return 지운 행의 수. 0이면 그 사이에 쓰였거나 새 링크로 바뀌었거나 기한이 지난 것이다
     */
    @Modifying
    @Query("delete from PasswordReset r where r.tokenHash = :tokenHash and r.expiresAt > :now")
    int use(byte[] tokenHash, Instant now);

    @Modifying
    @Query("delete from PasswordReset r where r.memberId = :memberId")
    void deleteByMemberId(long memberId);

    @Modifying
    @Query("delete from PasswordReset r where r.tokenHash = :tokenHash")
    void deleteByTokenHash(byte[] tokenHash);

    /** 기한이 지난 링크 정리. 다른 요청이 쓰는 행은 건너뛴다 (004 research R9) */
    @Transactional
    @Modifying
    @Query(nativeQuery = true, value = """
            delete from password_reset where member_id in (
                select member_id from password_reset where expires_at <= :now for update skip locked)""")
    void deleteExpired(Instant now);
}
