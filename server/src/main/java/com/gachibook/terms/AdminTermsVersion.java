package com.gachibook.terms;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

/** 관리자가 보는 약관 버전 (003 api 2장) */
public record AdminTermsVersion(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) TermsType type,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "종류마다 1부터 매기는 번호") int versionNo,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) TermsStatus status,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate effectiveDate,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "마크다운 원문") String body,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "동시 수정 확인용") long version) {

    static AdminTermsVersion of(TermsVersion terms, TermsStatus status) {
        return new AdminTermsVersion(terms.getId(), terms.getType(), terms.getVersionNo(), status,
                terms.getEffectiveDate(), terms.getBody(), terms.getVersion());
    }
}
