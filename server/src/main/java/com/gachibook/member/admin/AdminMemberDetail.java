package com.gachibook.member.admin;

import com.gachibook.host.review.HostApplicationState;
import com.gachibook.member.account.Member;
import com.gachibook.terms.TermsType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/** 운영자가 보는 회원 상세. 이메일과 연락처를 가리지 않는다 (011 FR-003, FR-004, A-09) */
public record AdminMemberDetail(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long memberId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String email,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "숫자만") String phone,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant joinedAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AdminMemberStatus status,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}, format = "date-time",
                description = "탈퇴 유예에만 있음") Instant withdrawnAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}, format = "date-time",
                description = "탈퇴 유예에만 있음") Instant deletionScheduledAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) HostApplicationState hostState,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "호스트 상세가 있는지") boolean hostRecorded,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "동의한 시각의 최신순")
        List<MemberConsent> consents) {

    public record MemberConsent(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) TermsType type,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int versionNo,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant consentedAt) {
    }

    static AdminMemberDetail of(Member member, HostApplicationState hostState, boolean hostRecorded,
            List<MemberConsent> consents) {
        return new AdminMemberDetail(member.getId(), member.getName(), member.getEmail(), member.getPhone(),
                member.getCreatedAt(), AdminMemberStatus.of(member.getStatus()), member.getWithdrawnAt(),
                member.getDeletionScheduledAt(), hostState, hostRecorded, consents);
    }

    // 개인정보가 로그에 남지 않게 함 (012 FR-005)
    @Override
    public String toString() {
        return "AdminMemberDetail[가림]";
    }
}
