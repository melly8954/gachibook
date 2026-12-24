package com.gachibook.operator.account;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

/**
 * 운영자 계정 저장소
 *
 * <p>로그인하면서 바뀌는 값은 갱신 쿼리로 바꾼다. 엔티티로 바꾸면 버전이 올라, 그 운영자가 로그인했다는 이유로
 * 최고 관리자의 저장이 거절된다(002 data-model 1장).
 */
public interface OperatorAccountRepository extends JpaRepository<OperatorAccount, Long> {

    Optional<OperatorAccount> findByEmail(String email);

    boolean existsByEmail(String email);

    /** 활성 최고 관리자를 잠그고 조회. 서로 기다리다 멈추지 않게 늘 ID 순서로 잠근다 (002 research R5) */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from OperatorAccount a where a.active and a.roleSuperAdmin order by a.id")
    List<OperatorAccount> lockActiveSuperAdmins();

    /** OTP 시간 칸 사용. 같은 칸을 동시에 두 번 써도 하나만 1을 돌려받는다 */
    @Modifying(flushAutomatically = true)
    @Query("""
            update OperatorAccount a set a.otpLastUsedStep = :step
             where a.id = :id and a.sessionEpoch = :sessionEpoch
               and (a.otpLastUsedStep is null or a.otpLastUsedStep < :step)""")
    int useOtpStep(long id, int sessionEpoch, long step);

    @Modifying(flushAutomatically = true)
    @Query("update OperatorAccount a set a.lastLoginAt = :now where a.id = :id")
    void recordLogin(long id, Instant now);
}
