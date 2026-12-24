package com.gachibook.member.account;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface MemberRepository extends JpaRepository<Member, Long> {

    /** @param email 저장 형태로 바꾼 이메일 */
    Optional<Member> findByEmail(String email);

    // 잠그는 순서는 어디서나 email_verification → login_failure → member (004 research R9)
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Member m where m.id = :id")
    Optional<Member> findForUpdate(long id);

    /** @param email 저장 형태로 바꾼 이메일 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Member m where m.email = :email")
    Optional<Member> findByEmailForUpdate(String email);

    /** 회원의 이메일. 삭제한 회원이면 비어 있다 */
    @Query("select m.email from Member m where m.id = :id and m.email is not null")
    Optional<String> findEmail(long id);

    /** 삭제 예정 시각이 지난 회원의 ID */
    @Query("select m.id from Member m where m.status = WITHDRAWING and m.deletionScheduledAt <= :now order by m.id")
    List<Long> findDueIds(Instant now);

    @Query("""
            select m.id from Member m
             where m.email = :email and m.status = WITHDRAWING and m.deletionScheduledAt <= :now""")
    Optional<Long> findDueIdByEmail(String email, Instant now);
}
