package com.gachibook.terms;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

/** 약관 버전 목록의 항목. 본문은 상세에서 본다 (003 api 2장) */
public record AdminTermsSummary(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) TermsType type,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "종류마다 1부터 매기는 번호") int versionNo,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) TermsStatus status,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate effectiveDate,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "동시 수정 확인용") long version) {

    static AdminTermsSummary of(TermsVersionRepository.Summary terms, TermsStatus status) {
        return new AdminTermsSummary(terms.getId(), terms.getType(), terms.getVersionNo(), status,
                terms.getEffectiveDate(), terms.getVersion());
    }
}
