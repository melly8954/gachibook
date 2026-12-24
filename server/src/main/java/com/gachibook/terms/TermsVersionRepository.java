package com.gachibook.terms;

import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface TermsVersionRepository extends JpaRepository<TermsVersion, Long> {

    /** 본문을 뺀 목록 항목. 본문이 길어 목록에서 읽지 않는다 */
    interface Summary {

        long getId();

        TermsType getType();

        int getVersionNo();

        LocalDate getEffectiveDate();

        long getVersion();
    }

    Page<Summary> findByType(TermsType type, Pageable pageable);

    Optional<TermsVersion> findFirstByTypeOrderByVersionNoDesc(TermsType type);

    Optional<TermsVersion> findFirstByTypeAndEffectiveDateLessThanEqualOrderByVersionNoDesc(TermsType type,
            LocalDate today);

    Optional<TermsVersion> findFirstByTypeAndEffectiveDateGreaterThanOrderByVersionNoDesc(TermsType type,
            LocalDate today);

    @Query("select coalesce(max(t.versionNo), 0) from TermsVersion t where t.type = :type and t.effectiveDate <= :today")
    int findCurrentNo(TermsType type, LocalDate today);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from TermsVersion t where t.id = :id")
    Optional<TermsVersion> findForUpdate(long id);

    // 서로 다른 순서로 잠가 교착이 생기지 않게 정렬
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select t from TermsVersion t where t.id in :ids order by t.id")
    List<TermsVersion> findForShare(List<Long> ids);
}
