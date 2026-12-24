package com.gachibook.member.passwordreset;

import com.gachibook.common.response.ApiResult;
import com.gachibook.member.account.MemberEmail;
import com.gachibook.member.account.NewPassword;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 비밀번호 재설정 API (004 member-api 2장)
 *
 * <p>API를 더하면 공개 API 목록({@code PublicApis})에도 올려야 한다.
 */
@RestController
@RequestMapping("/api/auth/password-resets")
public class PasswordResetController {

    // 이메일, 토큰, 비밀번호가 로그에 남지 않게 문자열로 바꿀 때 값을 뺀다 (012 FR-005)
    private static final String HIDDEN = "[가림]";
    private static final String NO_TOKEN = "재설정 링크를 다시 열어 주세요.";

    public record PasswordResetForm(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @MemberEmail String email) {

        @Override
        public String toString() {
            return "PasswordResetForm" + HIDDEN;
        }
    }

    public record PasswordResetVerifyForm(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "메일 링크의 토큰")
            @NotBlank(message = NO_TOKEN) String token) {

        @Override
        public String toString() {
            return "PasswordResetVerifyForm" + HIDDEN;
        }
    }

    public record PasswordResetConfirmForm(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "메일 링크의 토큰")
            @NotBlank(message = NO_TOKEN) String token,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NewPassword String newPassword) {

        @Override
        public String toString() {
            return "PasswordResetConfirmForm" + HIDDEN;
        }
    }

    public record PasswordResetRequested(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "다시 받을 수 있을 때까지 남은 시간")
            long resendAfterSeconds) {
    }

    private final PasswordResetService service;

    public PasswordResetController(PasswordResetService service) {
        this.service = service;
    }

    /** 재설정 메일 요청. 가입 여부와 관계없이 응답이 같다 */
    @PostMapping
    ApiResult<PasswordResetRequested> requestPasswordReset(@Valid @RequestBody PasswordResetForm form) {
        return ApiResult.ok(new PasswordResetRequested(service.request(form.email())));
    }

    /** 링크를 쓸 수 있는지 확인 */
    @PostMapping("/verify")
    ApiResult<Void> verifyPasswordReset(@Valid @RequestBody PasswordResetVerifyForm form) {
        service.verify(form.token());
        return ApiResult.ok();
    }

    /** 새 비밀번호 저장. 모든 기기가 로그아웃된다 */
    @PostMapping("/confirm")
    ApiResult<Void> confirmPasswordReset(@Valid @RequestBody PasswordResetConfirmForm form) {
        service.confirm(form.token(), form.newPassword());
        return ApiResult.ok();
    }
}
