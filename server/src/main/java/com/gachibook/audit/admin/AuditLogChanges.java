package com.gachibook.audit.admin;

import com.gachibook.audit.action.AuditChange;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** 작업 기록 하나의 전후 값 (012 audit-api 1장) */
public record AuditLogChanges(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<AuditChange> changes,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "탈퇴한 회원의 정보라 지웠는지") boolean erased) {

    /** @param changes 지웠으면 null */
    static AuditLogChanges of(List<AuditChange> changes) {
        return new AuditLogChanges(changes == null ? List.of() : changes, changes == null);
    }
}
