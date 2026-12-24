package com.gachibook.member.signup;

import com.gachibook.common.response.ApiResult;
import com.gachibook.member.account.MemberEmail;
import com.gachibook.member.auth.LoginResponses;
import com.gachibook.member.auth.LoginResponses.LoginResponse;
import com.gachibook.member.auth.MemberSessionService.Login;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * 회원가입 API (004 member-api 2장)
 *
 * <p>API를 더하면 공개 API 목록({@code PublicApis})에도 올려야 한다.
 */
@RestController
@RequestMapping("/api/auth")
public class SignupController {

    // 이메일과 코드가 로그에 남지 않게 문자열로 바꿀 때 값을 뺀다 (012 FR-005)
    private static final String HIDDEN = "[가림]";

    public record EmailCodeForm(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @MemberEmail String email) {

        @Override
        public String toString() {
            return "EmailCodeForm" + HIDDEN;
        }
    }

    public record EmailCodeVerifyForm(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @MemberEmail String email,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
            @NotNull(message = "인증 코드를 입력해 주세요.")
            @Pattern(regexp = "[0-9]{6}", message = "인증 코드 6자리를 입력해 주세요.") String code) {

        @Override
        public String toString() {
            return "EmailCodeVerifyForm" + HIDDEN;
        }
    }

    public record EmailCodeSent(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "코드를 쓸 수 있는 시간") long expiresInSeconds,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "다시 받을 수 있을 때까지 남은 시간")
            long resendAfterSeconds) {
    }

    public record EmailVerified(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "가입할 때 함께 보낼 토큰")
            String verificationToken,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "가입을 마쳐야 하는 시간") long expiresInSeconds) {

        @Override
        public String toString() {
            return "EmailVerified" + HIDDEN;
        }
    }

    private final EmailVerificationService verifications;
    private final SignupService service;
    private final LoginResponses responses;

    public SignupController(EmailVerificationService verifications, SignupService service, LoginResponses responses) {
        this.verifications = verifications;
        this.service = service;
        this.responses = responses;
    }

    /** 인증 코드 메일 요청 */
    @PostMapping("/email-codes")
    ApiResult<EmailCodeSent> sendSignupCode(@Valid @RequestBody EmailCodeForm form) {
        long resendAfterSeconds = verifications.sendCode(form.email());
        return ApiResult.ok(new EmailCodeSent(EmailVerification.CODE_LIFETIME.toSeconds(), resendAfterSeconds));
    }

    /** 인증 코드 확인 */
    @PostMapping("/email-codes/verify")
    ApiResult<EmailVerified> verifySignupCode(@Valid @RequestBody EmailCodeVerifyForm form) {
        String token = verifications.verify(form.email(), form.code());
        return ApiResult.ok(new EmailVerified(token, EmailVerification.VERIFIED_LIFETIME.toSeconds()));
    }

    /** 가입. 마치면 바로 로그인된다 */
    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    ResponseEntity<ApiResult<LoginResponse>> signUpMember(@Valid @RequestBody SignupForm form,
            HttpServletRequest request) {
        // C-08에는 로그인 유지 선택이 없음 (004 research R1)
        Login login = service.signUp(form, LoginResponses.kindOf(request, false), LoginResponses.previousToken(request));
        return responses.loggedIn(request, HttpStatus.CREATED, login);
    }
}
