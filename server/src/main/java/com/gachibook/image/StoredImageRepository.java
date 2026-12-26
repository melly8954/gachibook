package com.gachibook.image;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface StoredImageRepository extends JpaRepository<StoredImage, Long> {

    /** 사진을 붙일 때의 조회. 정리 작업이 붙이는 중인 사진을 지우지 않게 공유 잠금한다 (005 research R9) */
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select i from StoredImage i where i.id = :id")
    Optional<StoredImage> findForAttach(long id);

    /** 사진을 지울 때의 조회 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from StoredImage i where i.id = :id")
    Optional<StoredImage> findForDelete(long id);

    /** 회원이 그 용도로 올린 사진에 지울 표시. 파일은 다음 정리 작업이 지운다 (005 data-model 7장, 006 data-model 5장) */
    @Modifying
    @Query("""
            update StoredImage i set i.deleteRequestedAt = :now
             where i.uploaderType = MEMBER and i.uploaderId = :memberId and i.purpose = :purpose""")
    void requestDeletion(long memberId, ImagePurpose purpose, Instant now);
}
