package com.gachibook.operator.auth;

import com.gachibook.common.login.LoginEmail;
import com.gachibook.common.response.ApiResult;
import com.gachibook.operator.auth.OperatorLoginService.OtpEnrollment;
import com.gachibook.operator.auth.OperatorSessionService.Login;
import com.gachibook.operator.auth.OperatorSessionService.StartedLogin;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 운영자 로그인 단계 API (002 operator-api 1장)
 *
 * <p>로그인을 마치지 않아도 부를 수 있으므로 갱신 토큰 쿠키로 로그인 기록을 스스로 확인한다.
 * API를 더하면 공개 API 목록({@code PublicApis})에도 올려야 한다.
 */
@RestController
@RequestMapping(OperatorCookies.AUTH_PATH)
public class OperatorAuthController {

    // 요청 본문의 비밀번호와 코드가 로그에 남지 않게 문자열로 바꿀 때 값을 뺀다 (012 FR-005)
    private static final String HIDDEN = "[가림]";

    public record LoginForm(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
            @NotBlank(message = "이메일을 입력해 주십시오.")
            @Email(message = "이메일 형식에 맞게 입력해 주십시오.")
            @Size(max = LoginEmail.MAX_LENGTH, message = "이메일은 254자 이하로 입력해 주십시오.") String email,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
            @NotBlank(message = "비밀번호를 입력해 주십시오.") String password) {

        @Override
        public String toString() {
            return "LoginForm" + HIDDEN;
        }
    }

    public record OtpForm(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
            @NotNull(message = "인증 코드를 입력해 주십시오.")
            @Pattern(regexp = "[0-9]{6}", message = "인증 코드 6자리를 입력해 주십시오.") String code) {

        @Override
        public String toString() {
            return "OtpForm" + HIDDEN;
        }
    }

    public record LoginStageResponse(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) LoginStage stage) {
    }

    public record OtpEnrollmentResponse(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "QR 코드로 보일 주소") String otpauthUri,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "직접 입력할 키") String manualKey) {

        @Override
        public String toString() {
            return "OtpEnrollmentResponse" + HIDDEN;
        }
    }

    private final OperatorLoginAttempts attempts;
    private final OperatorLoginService service;
    private final OperatorSessionService sessions;
    private final LoginRecordCleaner cleaner;
    private final OperatorCookies cookies;

    public OperatorAuthController(OperatorLoginAttempts attempts, OperatorLoginService service,
            OperatorSessionService sessions, LoginRecordCleaner cleaner, OperatorCookies cookies) {
        this.attempts = attempts;
        this.service = service;
        this.sessions = sessions;
        this.cleaner = cleaner;
        this.cookies = cookies;
    }

    /** 이메일과 비밀번호로 로그인 시작 */
    @PostMapping("/login")
    ResponseEntity<ApiResult<LoginStageResponse>> loginOperator(@Valid @RequestBody LoginForm form) {
        cleaner.clean();
        StartedLogin started = attempts.login(form.email(), form.password());
        Login login = started.login();
        HttpHeaders headers = new HttpHeaders();
        cookies.writeLogin(headers, login.account().getId(), login.session().getId(), started.refreshToken());
        return ResponseEntity.ok().headers(headers).body(stage(login.stage()));
    }

    /** 지금 로그인 단계 조회 */
    @GetMapping("/session")
    ApiResult<LoginStageResponse> getOperatorLoginStage(
            @Parameter(hidden = true) @CookieValue(name = OperatorCookies.REFRESH, required = false) String token) {
        return stage(sessions.require(token).stage());
    }

    /** 등록한 인증 앱의 코드 확인 */
    @PostMapping("/otp")
    ApiResult<LoginStageResponse> verifyOperatorOtp(@Valid @RequestBody OtpForm form,
            @Parameter(hidden = true) @CookieValue(name = OperatorCookies.REFRESH, required = false) String token) {
        return stage(attempts.verifyOtp(token, form.code()));
    }

    /** 임시 비밀번호 변경 */
    @PostMapping("/password")
    ApiResult<LoginStageResponse> changeOperatorTempPassword(@Valid @RequestBody PasswordChangeForm form,
            @Parameter(hidden = true) @CookieValue(name = OperatorCookies.REFRESH, required = false) String token) {
        return stage(service.changePassword(token, form.currentPassword(), form.newPassword()));
    }

    /** OTP 등록 시작 */
    @PostMapping("/otp-enrollment")
    ApiResult<OtpEnrollmentResponse> startOperatorOtpEnrollment(
            @Parameter(hidden = true) @CookieValue(name = OperatorCookies.REFRESH, required = false) String token) {
        OtpEnrollment enrollment = service.startOtpEnrollment(token);
        return ApiResult.ok(new OtpEnrollmentResponse(enrollment.otpauthUri(), enrollment.manualKey()));
    }

    /** 첫 코드로 OTP 등록 마침 */
    @PostMapping("/otp-enrollment/confirm")
    ApiResult<LoginStageResponse> confirmOperatorOtpEnrollment(@Valid @RequestBody OtpForm form,
            @Parameter(hidden = true) @CookieValue(name = OperatorCookies.REFRESH, required = false) String token) {
        return stage(attempts.confirmOtpEnrollment(token, form.code()));
    }

    /** 접근 토큰 갱신 */
    @PostMapping("/refresh")
    ResponseEntity<ApiResult<LoginStageResponse>> refreshOperatorToken(
            @Parameter(hidden = true) @CookieValue(name = OperatorCookies.REFRESH, required = false) String token) {
        Login login = sessions.require(token);
        HttpHeaders headers = new HttpHeaders();
        cookies.writeAccess(headers, login.account().getId(), login.session().getId());
        return ResponseEntity.ok().headers(headers).body(stage(login.stage()));
    }

    /** 로그아웃 */
    @PostMapping("/logout")
    ResponseEntity<ApiResult<Void>> logoutOperator(
            @Parameter(hidden = true) @CookieValue(name = OperatorCookies.REFRESH, required = false) String token) {
        sessions.end(token);
        HttpHeaders headers = new HttpHeaders();
        cookies.clear(headers);
        return ResponseEntity.ok().headers(headers).body(ApiResult.ok());
    }

    private static ApiResult<LoginStageResponse> stage(LoginStage stage) {
        return ApiResult.ok(new LoginStageResponse(stage));
    }
}
