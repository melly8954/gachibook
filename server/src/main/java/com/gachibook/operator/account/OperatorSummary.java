package com.gachibook.operator.account;

import com.gachibook.common.security.Role;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/** 운영자 계정 목록의 항목 (002 A-23) */
public record OperatorSummary(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String email,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<Role> roles,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean active,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean otpEnrolled,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}, format = "date-time",
                description = "로그인한 적이 없으면 null")
        Instant lastLoginAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant createdAt) {

    static OperatorSummary from(OperatorAccount account) {
        return new OperatorSummary(account.getId(), account.getName(), account.getEmail(), account.getRoles(),
                account.isActive(), account.isOtpEnrolled(), account.getLastLoginAt(), account.getCreatedAt());
    }
}
