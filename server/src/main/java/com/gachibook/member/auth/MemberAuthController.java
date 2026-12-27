package com.gachibook.member.auth;

import com.gachibook.common.response.ApiResult;
import com.gachibook.member.account.MemberEmail;
import com.gachibook.member.auth.LoginResponses.LoginResponse;
import com.gachibook.member.auth.MemberSessionService.Login;
import com.gachibook.member.withdrawal.WithdrawalService;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 회원 로그인 API (004 member-api 2장)
 *
 * <p>API를 더하면 공개 API 목록({@code PublicApis})에도 올려야 한다.
 */
@RestController
@RequestMapping("/api/auth")
public class MemberAuthController {

    // 요청 본문의 비밀번호와 토큰이 로그에 남지 않게 문자열로 바꿀 때 값을 뺀다 (012 FR-005)
    private static final String HIDDEN = "[가림]";

    public record MemberLoginForm(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @MemberEmail String email,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
            @NotBlank(message = "비밀번호를 입력해 주세요.") String password,
            @Schema(description = "로그인 유지. 앱은 늘 유지하므로 무시한다") Boolean remember) {

        @Override
        public String toString() {
            return "MemberLoginForm" + HIDDEN;
        }
    }

    public record RefreshTokenForm(
            @Schema(description = "앱만 보낸다. 웹은 쿠키를 읽는다") String refreshToken,
            @Schema(description = "실시간 연결을 이어 가는 갱신이면 true. 로그인을 연장하지 않는다") Boolean background) {

        @Override
        public String toString() {
            return "RefreshTokenForm" + HIDDEN;
        }
    }

    private final MemberLoginService service;
    private final WithdrawalService withdrawals;
    private final MemberSessionService sessions;
    private final LoginResponses responses;

    public MemberAuthController(MemberLoginService service, WithdrawalService withdrawals,
            MemberSessionService sessions, LoginResponses responses) {
        this.service = service;
        this.withdrawals = withdrawals;
        this.sessions = sessions;
        this.responses = responses;
    }

    /** 이메일과 비밀번호로 로그인 */
    @PostMapping("/login")
    ResponseEntity<ApiResult<LoginResponse>> loginMember(@Valid @RequestBody MemberLoginForm form,
            HttpServletRequest request) {
        SessionKind kind = LoginResponses.kindOf(request, Boolean.TRUE.equals(form.remember()));
        Login login = service.login(form.email(), form.password(), kind, LoginResponses.previousToken(request));
        return responses.loggedIn(request, HttpStatus.OK, login);
    }

    /** 탈퇴를 철회하고 로그인. 탈퇴 유예가 아닌 계정이면 로그인과 같다 */
    @PostMapping("/withdrawal-cancellation")
    ResponseEntity<ApiResult<LoginResponse>> cancelMemberWithdrawal(@Valid @RequestBody MemberLoginForm form,
            HttpServletRequest request) {
        SessionKind kind = LoginResponses.kindOf(request, Boolean.TRUE.equals(form.remember()));
        Login login = withdrawals.cancel(form.email(), form.password(), kind, LoginResponses.previousToken(request));
        return responses.loggedIn(request, HttpStatus.OK, login);
    }

    /** 접근 토큰 갱신 */
    @PostMapping("/refresh")
    ResponseEntity<ApiResult<LoginResponse>> refreshMemberToken(@RequestBody(required = false) RefreshTokenForm form,
            HttpServletRequest request) {
        boolean background = form != null && Boolean.TRUE.equals(form.background());
        return responses.loggedIn(request, HttpStatus.OK, sessions.refresh(refreshToken(request, form), background));
    }

    /** 로그아웃 */
    @PostMapping("/logout")
    ResponseEntity<ApiResult<Void>> logoutMember(@RequestBody(required = false) RefreshTokenForm form,
            HttpServletRequest request) {
        sessions.end(refreshToken(request, form));
        return responses.loggedOut(request, ApiResult.ok());
    }

    private static String refreshToken(HttpServletRequest request, RefreshTokenForm form) {
        return LoginResponses.refreshToken(request, form == null ? null : form.refreshToken());
    }
}
