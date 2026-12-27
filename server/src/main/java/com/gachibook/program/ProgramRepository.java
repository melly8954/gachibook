package com.gachibook.program;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ProgramRepository extends JpaRepository<Program, Long> {

    @Query("select p from Program p where p.id = :id and p.hostMemberId = :memberId and p.deletedAt is null")
    Optional<Program> findOwned(long id, long memberId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Program p where p.id = :id and p.hostMemberId = :memberId and p.deletedAt is null")
    Optional<Program> findOwnedForUpdate(long id, long memberId);

    /** 호스트를 가리지 않는 잠금. 운영자의 처리에만 쓴다 (011 research R1) */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Program p where p.id = :id")
    Optional<Program> findForUpdate(long id);

    /** 공개 상태와 내용이 바뀌지 않게만 하는 잠금. 다른 공유 잠금과는 서로 기다리지 않는다 (008 research R2) */
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select p from Program p where p.id = :id")
    Optional<Program> findForShare(long id);

    /** 배너와 추천에 넣을 때의 조회. 한 번 공개했고 삭제하지 않은 것만 된다 (010 research R7) */
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select p from Program p where p.id = :id and p.status <> DRAFT and p.deletedAt is null")
    Optional<Program> findFeaturableForShare(long id);

    boolean existsByIdAndHostMemberIdAndDeletedAtIsNull(long id, long memberId);

    boolean existsByHostMemberIdAndStatus(long memberId, ProgramStatus status);

    /** 서로 기다리지 않게 번호 순서로 잠근다 (006 research R11) */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Program p where p.hostMemberId = :memberId and p.status = PUBLIC order by p.id")
    List<Program> findPublicForUpdate(long memberId);

    /** 삭제 표시된 것까지 번호 순서로 잠금 */
    @Query(value = "select id from program where host_member_id = :memberId order by id for update",
            nativeQuery = true)
    List<Long> findIdsForUpdate(long memberId);

    /** 사진 연결은 DB가 함께 지운다 */
    @Modifying
    @Query(value = "delete from program where id in (:ids)", nativeQuery = true)
    void deleteByIds(Collection<Long> ids);

    /** 삭제 표시된 프로그램에 붙은 사진도 쓰는 것으로 본다. 지난 예약과 운영자 조회에 보인다 (006 research R8) */
    @Query("select count(p) > 0 from Program p join p.images i where i.imageId = :imageId")
    boolean existsByImageId(long imageId);

    /** 정리할 프로그램 사진. 어느 프로그램에도 없고, 오래됐거나 지울 표시가 있는 것이다 (006 research R8) */
    @Query("""
            select i.id from StoredImage i
             where i.purpose = PROGRAM and (i.createdAt <= :uploadedBefore or i.deleteRequestedAt is not null)
               and not exists (select 1 from Program p join p.images used where used.imageId = i.id)
             order by i.id""")
    List<Long> findUnusedImageIds(Instant uploadedBefore);

    /** 엔티티로 읽으면 이어서 잠근 뒤에도 옛 값이 보이므로 값만 읽는다 */
    @Query("select p.hostMemberId from Program p where p.id = :id")
    Optional<Long> findHostMemberId(long id);

    /** 프로그램의 카테고리. 엔티티로 읽으면 이어서 잠근 뒤에도 옛 값이 보이므로 값만 읽는다 */
    @Query("select p.content.categoryId from Program p where p.id = :id")
    Optional<Long> findCategoryId(long id);
}
