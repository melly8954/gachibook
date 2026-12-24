package com.gachibook.member.signup;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface EmailVerificationRepository extends JpaRepository<EmailVerification, String> {

    // 동시에 보낸 코드도 정한 횟수만 확인하고, 확인 토큰을 한 번만 쓰게 함
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from EmailVerification v where v.email = :email")
    Optional<EmailVerification> findForUpdate(String email);

    /** 새 코드 저장. 이전 코드와 확인 토큰은 쓸 수 없게 된다 */
    @Transactional
    @Modifying
    @Query(nativeQuery = true, value = """
            insert into email_verification (email, code_hash, code_expires_at, failure_count)
            values (:email, :codeHash, :expiresAt, 0)
            on conflict (email) do update
               set code_hash = excluded.code_hash, code_expires_at = excluded.code_expires_at, failure_count = 0,
                   verified_token_hash = null, verified_expires_at = null""")
    void replaceCode(String email, String codeHash, Instant expiresAt);

    /** 기한이 지난 코드와 확인 토큰 정리. 다른 요청이 쓰는 행은 건너뛴다 (004 research R9) */
    @Transactional
    @Modifying
    @Query(nativeQuery = true, value = """
            delete from email_verification where email in (
                select email from email_verification where coalesce(verified_expires_at, code_expires_at) <= :now
                   for update skip locked)""")
    void deleteExpired(Instant now);
}
