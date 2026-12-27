package com.gachibook.home.banner;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface BannerRepository extends JpaRepository<Banner, Long> {

    @Query("select coalesce(max(b.displayOrder), 0) from Banner b")
    int findLastDisplayOrder();

    boolean existsByImageId(long imageId);

    /** 정리할 배너 사진. 어느 배너에도 없고 오래된 것이다 (010 research R5) */
    @Query("""
            select i.id from StoredImage i
             where i.purpose = BANNER and i.createdAt <= :uploadedBefore
               and not exists (select 1 from Banner b where b.imageId = i.id)
             order by i.id""")
    List<Long> findUnusedImageIds(Instant uploadedBefore);
}
