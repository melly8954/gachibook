package com.gachibook.member.signup;

import com.gachibook.member.account.MemberEmail;
import com.gachibook.member.account.MemberName;
import com.gachibook.member.account.NewPassword;
import com.gachibook.member.account.PhoneNumber;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

/** 가입 요청. 비밀번호 확인 칸은 화면에서만 비교한다 (004 member-api 2장) */
public record SignupForm(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @MemberEmail String email,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "이메일을 확인하고 받은 토큰")
        String verificationToken,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NewPassword String password,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @MemberName.Valid String name,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "하이픈과 공백이 있어도 된다")
        @PhoneNumber.Valid String phone,
        // 004 FR-001: 만 14세 이상만 가입 가능
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = AGE) @AssertTrue(message = AGE) Boolean ageConfirmed,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "동의한 이용약관 버전의 ID")
        @NotNull(message = "이용약관에 동의해 주세요.") Long termsOfServiceId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "동의한 개인정보 수집·이용 동의문 버전의 ID")
        @NotNull(message = "개인정보 수집·이용에 동의해 주세요.") Long privacyConsentId) {

    private static final String AGE = "만 14세 이상인지 확인해 주세요.";

    // 비밀번호와 개인정보가 로그에 남지 않게 함 (012 FR-005)
    @Override
    public String toString() {
        return "SignupForm[가림]";
    }
}
