package com.gachibook.audit.action;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/** 바꾸기 전과 후의 값을 기록할 모양으로 바꾸는 도구 (012 research R6) */
public final class AuditChanges {

    private AuditChanges() {
    }

    /** 등록. 모든 항목을 적는다 */
    public static List<AuditChange> created(AuditValues after) {
        return after.asMap().entrySet().stream()
                .map(item -> new AuditChange(item.getKey(), null, item.getValue())).toList();
    }

    /** 삭제. 모든 항목을 적는다 */
    public static List<AuditChange> deleted(AuditValues before) {
        return before.asMap().entrySet().stream()
                .map(item -> new AuditChange(item.getKey(), item.getValue(), null)).toList();
    }

    /** 수정. 바뀐 항목만 적으며, 하나도 없으면 비어 있다. 두 값의 항목은 같아야 한다 */
    public static List<AuditChange> between(AuditValues before, AuditValues after) {
        Map<String, String> old = before.asMap();
        return after.asMap().entrySet().stream()
                .filter(item -> !Objects.equals(old.get(item.getKey()), item.getValue()))
                .map(item -> new AuditChange(item.getKey(), old.get(item.getKey()), item.getValue())).toList();
    }

    /** 순서 바꾸기. 전후의 이름을 차례대로 적는다 */
    public static List<AuditChange> reordered(List<String> before, List<String> after) {
        return List.of(new AuditChange("순서", String.join(", ", before), String.join(", ", after)));
    }

    /** 값을 남기면 안 되는 항목. 바뀐 사실만 적는다 (012 FR-005) */
    public static List<AuditChange> secret(String label) {
        return List.of(new AuditChange(label, null, "바뀜"));
    }
}
