package com.gachibook.member.account;

import com.gachibook.common.response.ApiResult;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.common.security.AuthenticatedPrincipal;
import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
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
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long version) {

        static MyInfo of(Member member) {
            return new MyInfo(member.getId(), member.getEmail(), member.getName(), member.getPhone(),
                    member.getVersion());
        }
    }

    private final MemberRepository members;

    public MyInfoController(MemberRepository members) {
        this.members = members;
    }

    /** 내 정보 조회 */
    @GetMapping
    ApiResult<MyInfo> getMyInfo(@AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return members.findById(principal.id()).filter(Member::isActive).map(MyInfo::of).map(ApiResult::ok)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHENTICATED));
    }
}
