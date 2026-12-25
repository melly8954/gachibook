package com.gachibook.host.profile;

import io.swagger.v3.oas.annotations.media.Schema;

/** 응답에 담는 호스트 정보. 연락처와 사업자등록번호는 숫자만이다 (005 host-api 1장) */
public record HostInfoView(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) HostKind kind,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String activityName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String intro,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "숫자만") String phone,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                description = "상호. 개인이면 null") String businessName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                description = "숫자만. 개인이면 null") String businessNumber) {

    public static HostInfoView from(HostInfo info) {
        return new HostInfoView(info.getKind(), info.getActivityName(), info.getIntro(), info.getPhone(),
                info.getBusinessName(), info.getBusinessNumber());
    }

    // 개인정보가 로그에 남지 않게 함 (012 FR-005)
    @Override
    public String toString() {
        return "HostInfoView[가림]";
    }
}
