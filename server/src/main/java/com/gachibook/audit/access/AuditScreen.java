package com.gachibook.audit.access;

import com.fasterxml.jackson.annotation.JsonValue;
import java.util.stream.Stream;

/** 접근 기록이 남는 화면 (012 audit-api 2장) */
public enum AuditScreen {
    A_05, A_06, A_07, A_08, A_09, A_12, A_13, A_26, H_07, H_08;

    /** 화면 ID. 예: A-05 */
    @JsonValue
    public String code() {
        return name().replace('_', '-');
    }

    /** @throws IllegalArgumentException 없는 화면일 때 */
    public static AuditScreen of(String code) {
        return Stream.of(values()).filter(screen -> screen.code().equals(code)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("없는 화면: " + code));
    }
}
