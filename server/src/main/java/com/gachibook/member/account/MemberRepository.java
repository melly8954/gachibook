package com.gachibook.member.account;

import jakarta.persistence.LockModeType;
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
}
