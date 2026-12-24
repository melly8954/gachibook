package com.gachibook.terms;

import java.time.LocalDate;

/** 약관 버전의 상태. 저장하지 않고 조회할 때 정한다 (003 research R1) */
public enum TermsStatus {
    /** 시행 예정 */
    UPCOMING,
    /** 현재 */
    CURRENT,
    /** 이전 */
    PREVIOUS;

    /**
     * 오늘의 상태 판단
     *
     * @param currentNo 그 종류에서 시행된 버전 중 가장 큰 번호
     */
    static TermsStatus of(int versionNo, LocalDate effectiveDate, LocalDate today, int currentNo) {
        if (effectiveDate.isAfter(today)) {
            return UPCOMING;
        }
        return versionNo == currentNo ? CURRENT : PREVIOUS;
    }
}
