package com.gachibook.operator.account;

import com.gachibook.common.security.Role;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/** 운영자 계정 상세 (002 A-24) */
public record OperatorDetail(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String email,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<Role> roles,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean active,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean otpEnrolled,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}, format = "date-time",
                description = "로그인한 적이 없으면 null")
        Instant lastLoginAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant createdAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long version,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean passwordChangeRequired,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}, format = "date-time",
                description = "임시 비밀번호가 없으면 null")
        Instant tempPasswordExpiresAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "보고 있는 본인의 계정인지 여부") boolean self) {

    static OperatorDetail of(OperatorAccount account, long viewerId) {
        return new OperatorDetail(account.getId(), account.getName(), account.getEmail(), account.getRoles(),
                account.isActive(), account.isOtpEnrolled(), account.getLastLoginAt(), account.getCreatedAt(),
                account.getVersion(), account.isPasswordChangeRequired(), account.getTempPasswordExpiresAt(),
                account.getId() == viewerId);
    }
}
