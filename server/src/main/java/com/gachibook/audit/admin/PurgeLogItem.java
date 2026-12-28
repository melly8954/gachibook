package com.gachibook.audit.admin;

import com.gachibook.audit.purge.PurgeLog;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/** 파기 기록 한 줄 (012 audit-api 3장) */
public record PurgeLogItem(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant createdAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long memberId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "지운 항목의 이름") List<String> items,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String reason,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "처리 주체") String processedBy) {

    static PurgeLogItem of(PurgeLog log) {
        return new PurgeLogItem(log.getId(), log.getCreatedAt(), log.getMemberId(), log.getItems(), log.getReason(),
                log.getProcessedBy());
    }
}
