package com.gachibook.member.account;

import com.gachibook.common.response.ApiResult;
import com.gachibook.common.security.AuthenticatedPrincipal;
import com.gachibook.common.security.Role;
import com.gachibook.member.auth.MemberPrincipalResolver;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 로그인한 회원 자신의 정보 API (004 C-11, member-api 3장) */
@RestController
@RequestMapping("/api/me")
public class MyInfoController {

    public record MyInfo(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String email,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "숫자만") String phone,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long version,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "호스트 센터를 쓸 수 있는지 여부")
            boolean host) {

        // 005 research R12: 호스트 역할은 요청마다 다시 읽으므로 그 값을 그대로 씀
        static MyInfo of(Member member, AuthenticatedPrincipal principal) {
            return new MyInfo(member.getId(), member.getEmail(), member.getName(), member.getPhone(),
                    member.getVersion(), principal.roles().contains(Role.HOST));
        }

        // 개인정보가 로그에 남지 않게 함 (012 FR-005)
        @Override
        public String toString() {
            return "MyInfo[가림]";
        }
    }

    public record MyInfoForm(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @MemberName.Valid String name,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "하이픈과 공백이 있어도 된다")
            @PhoneNumber.Valid String phone,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "조회할 때 받은 버전")
            @NotNull(message = "버전이 필요해요. 새로고침한 뒤 다시 시도해 주세요.") Long version) {

        // 개인정보가 로그에 남지 않게 함 (012 FR-005)
        @Override
        public String toString() {
            return "MyInfoForm[가림]";
        }
    }

    public record MyPasswordForm(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
            @NotBlank(message = "현재 비밀번호를 입력해 주세요.") String currentPassword,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NewPassword String newPassword) {

        @Override
        public String toString() {
            return "MyPasswordForm[가림]";
        }
    }

    private final MyInfoService service;

    public MyInfoController(MyInfoService service) {
        this.service = service;
    }

    /** 내 정보 조회 */
    @GetMapping
    ApiResult<MyInfo> getMyInfo(@AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(MyInfo.of(service.get(principal.id()), principal));
    }

    /** 이름과 연락처 수정. 이메일은 바꿀 수 없다 */
    @PutMapping
    ApiResult<MyInfo> updateMyInfo(@AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody MyInfoForm form) {
        return ApiResult.ok(MyInfo.of(service.update(principal.id(), form.name(), form.phone(), form.version()),
                principal));
    }

    /** 비밀번호 변경. 다른 기기는 로그아웃된다 */
    @PutMapping("/password")
    ApiResult<MyInfo> changeMyPassword(@AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody MyPasswordForm form, HttpServletRequest request) {
        return ApiResult.ok(MyInfo.of(service.changePassword(principal.id(),
                MemberPrincipalResolver.currentSessionId(request), form.currentPassword(), form.newPassword()),
                principal));
    }
}
