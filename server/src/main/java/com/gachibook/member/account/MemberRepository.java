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

    boolean existsByIdAndStatusNot(long id, MemberStatus status);

    // 잠그는 순서는 어디서나 email_verification → login_failure → member (004 research R9)
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Member m where m.id = :id")
    Optional<Member> findForUpdate(long id);

    /** 회원의 상태가 바뀌지 않게만 하는 잠금. 같은 회원의 다른 공유 잠금과는 서로 기다리지 않는다 */
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select m from Member m where m.id = :id")
    Optional<Member> findForShare(long id);

    /** @param email 저장 형태로 바꾼 이메일 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Member m where m.email = :email")
    Optional<Member> findByEmailForUpdate(String email);

    /** 회원의 이메일. 삭제한 회원이면 비어 있다 */
    @Query("select m.email from Member m where m.id = :id and m.email is not null")
    Optional<String> findEmail(long id);

    /** 활성 회원이 활동 중이거나 정지된 호스트인지 여부. 활성 회원이 아니면 비어 있다. 요청마다 부르므로 한 번에 읽는다 */
    @Query("""
            select case when h.id is null then false else true end
              from Member m left join Host h on h.memberId = m.id and h.status in (ACTIVE, SUSPENDED)
             where m.id = :id and m.status = ACTIVE""")
    Optional<Boolean> findActiveIsHost(long id);

    /** 삭제 예정 시각이 지난 회원의 ID */
    @Query("select m.id from Member m where m.status = WITHDRAWING and m.deletionScheduledAt <= :now order by m.id")
    List<Long> findDueIds(Instant now);

    @Query("""
            select m.id from Member m
             where m.email = :email and m.status = WITHDRAWING and m.deletionScheduledAt <= :now""")
    Optional<Long> findDueIdByEmail(String email, Instant now);
}
