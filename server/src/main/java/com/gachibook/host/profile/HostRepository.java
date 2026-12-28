package com.gachibook.host.profile;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface HostRepository extends JpaRepository<Host, Long> {

    Optional<Host> findByMemberId(long memberId);

    /** 상태나 내용을 바꿀 때의 조회. 프로필을 고치는 중이어도 정지와 승인이 버전 충돌로 막히지 않게 잠그고 읽는다 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from Host h where h.memberId = :memberId")
    Optional<Host> findForUpdate(long memberId);

    /** 어느 호스트의 프로필 사진이나 공간 사진으로 붙어 있는지 */
    @Query("""
            select count(h) > 0 from Host h
             where h.profileImageId = :imageId
                or exists (select 1 from h.spaceImages space where space.imageId = :imageId)""")
    boolean existsByImageId(long imageId);

    /** 정리할 호스트 사진. 프로필 사진으로도 공간 사진으로도 쓰지 않고, 오래됐거나 지울 표시가 있는 것이다 (005 research R9) */
    @Query("""
            select i.id from StoredImage i
             where i.purpose = PROFILE and (i.createdAt <= :uploadedBefore or i.deleteRequestedAt is not null)
               and not exists (select 1 from Host h where h.profileImageId = i.id)
               and not exists (select 1 from Host h join h.spaceImages space where space.imageId = i.id)
             order by i.id""")
    List<Long> findUnusedImageIds(Instant uploadedBefore);

    @Modifying
    @Query("delete from Host h where h.memberId = :memberId")
    int deleteByMemberId(long memberId);
}
