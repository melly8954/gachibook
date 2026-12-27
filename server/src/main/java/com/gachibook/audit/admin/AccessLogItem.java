package com.gachibook.audit.admin;

import com.gachibook.audit.access.AccessActorType;
import com.gachibook.audit.access.AccessCondition;
import com.gachibook.audit.access.AccessKind;
import com.gachibook.audit.access.AccessLog;
import com.gachibook.audit.access.AuditScreen;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/** 접근 기록 한 줄 (012 audit-api 2장) */
public record AccessLogItem(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant createdAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AccessKind kind,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AccessActorType actorType,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"integer", "null"}, format = "int64",
                description = "호스트의 조회이거나 없는 이메일의 로그인 실패이면 null") Long operatorId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                description = "볼 때의 이름. 호스트의 조회와 로그인 실패이면 null") String operatorName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                description = "볼 때의 이메일. 호스트의 조회와 로그인 실패이면 null") String operatorEmail,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                description = "입력한 이메일. 로그인에만 있음") String loginEmail,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true,
                description = "조회한 호스트. 운영자의 기록이면 null") AuditMember host,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true,
                description = "로그인이면 null") AuditScreen screen,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "정보가 보인 회원") List<AuditMember> subjects,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "찾거나 내려받은 조건. 검색어는 가린 값이다")
        List<AccessCondition> conditions,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"integer", "null"}, format = "int32",
                description = "내려받은 건수. 내려받기에만 있음") Integer resultCount,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"boolean", "null"},
                description = "원본인지 여부. 내려받기에만 있음") Boolean original,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                description = "원본을 내려받은 사유") String reason,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "접속 위치") String clientAddress) {

    static AccessLogItem of(AccessLog log, AuditMembers members) {
        return new AccessLogItem(log.getId(), log.getCreatedAt(), log.getKind(), log.getActorType(),
                log.getOperatorId(), log.getOperatorName(), log.getOperatorEmail(), log.getLoginEmail(),
                log.getHostMemberId() == null ? null : members.of(log.getHostMemberId()),
                log.getScreen() == null ? null : AuditScreen.of(log.getScreen()),
                log.getSubjectMemberIds().stream().map(members::of).toList(), log.getConditions(),
                log.getResultCount(), log.getOriginal(), log.getReason(), log.getClientAddress());
    }
}
