package com.gachibook.terms;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

/** 손님이 보는 약관. 이전 버전은 주지 않는다 (003 api 1장) */
public record PublicTerms(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) TermsType type,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) PublicTermsVersion current,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"object", "null"}, description = "시행 예정 버전. 없으면 null")
        PublicTermsVersion upcoming) {

    public record PublicTermsVersion(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int versionNo,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate effectiveDate,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "마크다운 원문") String body) {

        static PublicTermsVersion from(TermsVersion terms) {
            return new PublicTermsVersion(terms.getId(), terms.getVersionNo(), terms.getEffectiveDate(),
                    terms.getBody());
        }
    }
}
