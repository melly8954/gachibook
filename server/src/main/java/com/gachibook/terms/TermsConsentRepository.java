package com.gachibook.terms;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface TermsConsentRepository extends JpaRepository<TermsConsent, Long> {

    @Modifying
    @Query("delete from TermsConsent c where c.memberId = :memberId")
    void deleteByMemberId(long memberId);
}
