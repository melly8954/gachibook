package com.gachibook.notice;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface NoticeRepository extends JpaRepository<Notice, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select n from Notice n where n.id = :id")
    Optional<Notice> findForUpdate(long id);

    /** 배너가 연결할 때의 조회. 전체 대상만 되고, 저장하는 사이에 지워지거나 바뀌지 않게 한다 (010 research R10) */
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select n from Notice n where n.id = :id and n.audience = ALL")
    Optional<Notice> findForAllForShare(long id);

    @Query("select count(n) > 0 from Notice n join n.imageIds used where used = :imageId")
    boolean existsByImageId(long imageId);

    /** 정리할 공지 사진. 어느 공지에도 없고 오래된 것이다 (010 research R5) */
    @Query("""
            select i.id from StoredImage i
             where i.purpose = NOTICE and i.createdAt <= :uploadedBefore
               and not exists (select 1 from Notice n join n.imageIds used where used = i.id)
             order by i.id""")
    List<Long> findUnusedImageIds(Instant uploadedBefore);
}
