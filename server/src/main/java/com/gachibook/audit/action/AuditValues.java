package com.gachibook.audit.action;

import java.util.LinkedHashMap;
import java.util.Map;

/** 어느 때의 항목과 값. 화면에 보이는 이름과 글로 담고, 담은 순서대로 기록한다 (012 research R6) */
public final class AuditValues {

    private static final String NONE = "없음";

    private final Map<String, String> values = new LinkedHashMap<>();

    /** @param value 값을 비워 둔 항목이면 null */
    public AuditValues add(String label, String value) {
        values.put(label, value == null ? NONE : value);
        return this;
    }

    public AuditValues add(String label, boolean value) {
        return add(label, value ? "예" : "아니요");
    }

    Map<String, String> asMap() {
        return values;
    }
}
