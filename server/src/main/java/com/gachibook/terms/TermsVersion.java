package com.gachibook.terms;

import com.gachibook.common.persistence.MutableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.LocalDate;

/** 약관 버전. 종류와 번호는 만든 뒤 바꾸지 않는다 (003 data-model 3장) */
@Entity
public class TermsVersion extends MutableEntity {

    static final int BODY_MAX_LENGTH = 50_000;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private TermsType type;

    // 동시 수정용 version과 다른, 사용자에게 보이는 번호
    @Column(nullable = false, updatable = false)
    private int versionNo;

    @Column(nullable = false, columnDefinition = "text")
    private String body;

    @Column(nullable = false)
    private LocalDate effectiveDate;

    protected TermsVersion() {
    }

    TermsVersion(TermsType type, int versionNo, String body, LocalDate effectiveDate) {
        this.type = type;
        this.versionNo = versionNo;
        this.body = body;
        this.effectiveDate = effectiveDate;
    }

    void change(String body, LocalDate effectiveDate) {
        this.body = body;
        this.effectiveDate = effectiveDate;
    }

    boolean isUpcoming(LocalDate today) {
        return effectiveDate.isAfter(today);
    }

    public TermsType getType() {
        return type;
    }

    public int getVersionNo() {
        return versionNo;
    }

    public String getBody() {
        return body;
    }

    public LocalDate getEffectiveDate() {
        return effectiveDate;
    }
}
