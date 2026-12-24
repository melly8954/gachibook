package com.gachibook.terms;

import com.gachibook.common.persistence.RecordEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;

/** 약관 동의 기록. 만든 시각이 동의한 시각이다 (003 data-model 4장) */
@Entity
public class TermsConsent extends RecordEntity {

    @Column(nullable = false)
    private long memberId;

    @Column(nullable = false)
    private long termsVersionId;

    protected TermsConsent() {
    }

    TermsConsent(long memberId, long termsVersionId) {
        this.memberId = memberId;
        this.termsVersionId = termsVersionId;
    }

    public long getMemberId() {
        return memberId;
    }

    public long getTermsVersionId() {
        return termsVersionId;
    }
}
