package com.gachibook.host.profile;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** 프로필 수정 요청 (005 FR-005, host-api 2장). 활동명은 변경 요청으로만 바꾼다 */
@HostInfoForm.BusinessInfo
public record HostProfileForm(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "개인인지 사업자인지 골라 주세요.") HostKind kind,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        @TextLength(max = HostInfo.INTRO_MAX_LENGTH, message = "소개는 1~1,000자로 입력해 주세요.") String intro,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "하이픈과 공백이 있어도 된다")
        @HostPhone.Valid String phone,
        @Schema(description = "상호. 사업자이면 필요하고 개인이면 무시한다", types = {"string", "null"}) String businessName,
        @Schema(description = "사업자등록번호. 하이픈이 있어도 된다. 사업자이면 필요하고 개인이면 무시한다",
                types = {"string", "null"}) String businessNumber,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"integer", "null"}, format = "int64",
                description = "PROFILE 용도로 올린 자기 사진. null이면 사진을 뺀다") Long profileImageId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED,
                description = "PROFILE 용도로 올린 자기 공간 사진. 보이는 순서로 3개까지")
        @NotNull(message = "공간 사진이 없으면 빈 목록을 보내 주세요.")
        @Size(max = 3, message = "공간 사진은 3장까지 넣을 수 있어요.") List<@NotNull Long> spaceImageIds,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "화면에서 본 버전이 필요해요.") Long version) implements BusinessFields {

    HostInfo toInfo(String activityName) {
        return new HostInfo(kind, activityName, intro, phone, businessName, businessNumber);
    }

    // 개인정보가 로그에 남지 않게 함 (012 FR-005)
    @Override
    public String toString() {
        return "HostProfileForm[가림]";
    }
}
