package com.gachibook.member.withdrawal;

import com.gachibook.common.response.ApiResult;
import com.gachibook.common.security.AuthenticatedPrincipal;
import com.gachibook.member.account.WithdrawalSchedule;
import com.gachibook.member.auth.LoginResponses;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 회원 탈퇴 API (004 member-api 3장). 철회는 로그인 전에 하므로 {@code MemberAuthController}에 있다 */
@RestController
@RequestMapping("/api/me/withdrawal")
public class WithdrawalController {

    private final WithdrawalService service;
    private final LoginResponses responses;

    public WithdrawalController(WithdrawalService service, LoginResponses responses) {
        this.service = service;
        this.responses = responses;
    }

    /** 지금 탈퇴하면 정해질 삭제 예정 시각 조회 */
    @GetMapping
    ApiResult<WithdrawalSchedule> getWithdrawalSchedule() {
        return ApiResult.ok(new WithdrawalSchedule(service.deletionTimeIfWithdrawnNow()));
    }

    /** 탈퇴. 모든 기기가 로그아웃된다 */
    @PostMapping
    ResponseEntity<ApiResult<WithdrawalSchedule>> withdrawMember(
            @AuthenticationPrincipal AuthenticatedPrincipal principal, HttpServletRequest request) {
        return responses.loggedOut(request,
                ApiResult.ok(new WithdrawalSchedule(service.withdraw(principal.id()))));
    }
}
