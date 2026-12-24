package com.gachibook.operator.account;

import com.gachibook.common.response.ApiResult;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.common.security.AnyOperator;
import com.gachibook.common.security.AuthenticatedPrincipal;
import com.gachibook.common.security.Role;
import com.gachibook.operator.auth.OperatorPasswordChanger;
import com.gachibook.operator.auth.OperatorPrincipalResolver;
import com.gachibook.operator.auth.PasswordChangeForm;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 로그인한 운영자 자신의 계정 API (002 A-03, operator-api 2장) */
@RestController
@RequestMapping("/api/admin/me")
@AnyOperator
public class MyAccountController {

    public record MyAccount(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String email,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<Role> roles,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean otpEnrolled,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "쓸 수 있는 메뉴 묶음")
            List<MenuGroup> menuGroups) {
    }

    private final OperatorAccountRepository accounts;
    private final OperatorPasswordChanger passwordChanger;

    public MyAccountController(OperatorAccountRepository accounts, OperatorPasswordChanger passwordChanger) {
        this.accounts = accounts;
        this.passwordChanger = passwordChanger;
    }

    /** 내 계정 조회 */
    @GetMapping
    ApiResult<MyAccount> getMyOperatorAccount(@AuthenticationPrincipal AuthenticatedPrincipal principal) {
        OperatorAccount account = accounts.findById(principal.id())
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHENTICATED));
        return ApiResult.ok(new MyAccount(account.getId(), account.getName(), account.getEmail(), account.getRoles(),
                account.isOtpEnrolled(), MenuGroup.of(account.getRoles())));
    }

    /** 내 비밀번호 변경. 다른 곳의 로그인은 끝난다 */
    @PutMapping("/password")
    ApiResult<Void> changeMyOperatorPassword(@Valid @RequestBody PasswordChangeForm form, HttpServletRequest request) {
        passwordChanger.changeMine(OperatorPrincipalResolver.currentSessionId(request), form.currentPassword(),
                form.newPassword());
        return ApiResult.ok();
    }
}
