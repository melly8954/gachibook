package com.gachibook.member.admin;

import com.gachibook.common.privacy.EmailMask;
import com.gachibook.common.privacy.PhoneMask;
import com.gachibook.member.account.Member;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/** 운영자의 회원 목록의 행. 이메일과 연락처는 가린 값만 있다 (011 FR-004, A-08) */
public record AdminMemberItem(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long memberId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maskedEmail,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maskedPhone,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant joinedAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "활동 중이거나 정지된 호스트인지") boolean host,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AdminMemberStatus status,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}, format = "date-time",
                description = "탈퇴 유예에만 있음") Instant deletionScheduledAt) {

    static AdminMemberItem of(Member member, boolean host) {
        return new AdminMemberItem(member.getId(), member.getName(), EmailMask.mask(member.getEmail()),
                PhoneMask.mask(member.getPhone()), member.getCreatedAt(), host,
                AdminMemberStatus.of(member.getStatus()), member.getDeletionScheduledAt());
    }

    // 개인정보가 로그에 남지 않게 함 (012 FR-005)
    @Override
    public String toString() {
        return "AdminMemberItem[가림]";
    }
}
