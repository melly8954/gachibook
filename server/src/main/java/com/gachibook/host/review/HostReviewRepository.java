package com.gachibook.host.review;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface HostReviewRepository extends JpaRepository<HostReview, Long> {

    /** 회원의 마지막 요청 */
    Optional<HostReview> findFirstByMemberIdAndTypeOrderByIdDesc(long memberId, ReviewType type);

    /** 회원의 심사 중인 요청. 종류와 관계없이 하나뿐이다 (005 research R1) */
    @Query("select r from HostReview r where r.memberId = :memberId and r.status = PENDING")
    Optional<HostReview> findPending(long memberId);

    /** 요청한 회원의 번호. 회원을 잠그기 전에 요청을 엔티티로 읽으면 잠근 뒤에도 옛 값이 보일 수 있어 따로 읽는다 */
    @Query("select r.memberId from HostReview r where r.id = :id")
    Optional<Long> findMemberId(long id);

    @Modifying
    @Query("delete from HostReview r where r.memberId = :memberId")
    void deleteByMemberId(long memberId);
}
