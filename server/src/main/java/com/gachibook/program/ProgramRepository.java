package com.gachibook.program;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface ProgramRepository extends JpaRepository<Program, Long> {

    @Query("select p from Program p where p.id = :id and p.hostMemberId = :memberId and p.deletedAt is null")
    Optional<Program> findOwned(long id, long memberId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Program p where p.id = :id and p.hostMemberId = :memberId and p.deletedAt is null")
    Optional<Program> findOwnedForUpdate(long id, long memberId);

    boolean existsByIdAndHostMemberIdAndDeletedAtIsNull(long id, long memberId);

    /** 프로그램의 카테고리. 엔티티로 읽으면 이어서 잠근 뒤에도 옛 값이 보이므로 값만 읽는다 */
    @Query("select p.content.categoryId from Program p where p.id = :id")
    Optional<Long> findCategoryId(long id);
}
