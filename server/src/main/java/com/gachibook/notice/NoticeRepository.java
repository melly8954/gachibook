package com.gachibook.notice;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface NoticeRepository extends JpaRepository<Notice, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select n from Notice n where n.id = :id")
    Optional<Notice> findForUpdate(long id);

    /** 배너가 연결할 때의 조회. 전체 대상만 되고, 저장하는 사이에 지워지거나 바뀌지 않게 한다 (010 research R10) */
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select n from Notice n where n.id = :id and n.audience = ALL")
    Optional<Notice> findForAllForShare(long id);

    /** 알림을 보낼 공지의 번호 (010 research R9) */
    @Query("""
            select n.id from Notice n
             where n.notifyDue and n.status = PUBLISHED and n.publishAt <= :now
             order by n.publishAt, n.id""")
    List<Long> findAlertDueIds(Instant now);

    /** 알림을 보낸 것으로 적기. 운영자가 화면에서 본 버전이 어긋나지 않게 두 열만 바꾼다 (010 research R9) */
    @Modifying
    @Query("update Notice n set n.notifyDue = false, n.notifiedAt = :now where n.id = :id")
    void markNotified(long id, Instant now);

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
