package com.gachibook.host.profile;

import com.gachibook.common.response.ApiResult;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.common.security.AuthenticatedPrincipal;
import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 호스트 센터의 모든 화면이 함께 쓰는 API (005 host-api 2장) */
@RestController
@RequestMapping("/api/host/me")
public class HostCenterController {

    /** 로그인한 호스트의 활동명과 상태 */
    public record MyHost(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String activityName,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, allowableValues = {"ACTIVE", "SUSPENDED"})
            HostStatus status) {
    }

    private final HostRepository hosts;

    public HostCenterController(HostRepository hosts) {
        this.hosts = hosts;
    }

    /** 활동명과 정지 상태 조회 */
    @GetMapping
    ApiResult<MyHost> getMyHost(@AuthenticationPrincipal AuthenticatedPrincipal principal) {
        // 권한을 확인한 뒤 이 조회 전에 그만둔 경우도 호스트가 아닌 것으로 답함
        return hosts.findByMemberId(principal.id()).filter(host -> host.getStatus() != HostStatus.RESIGNED)
                .map(host -> ApiResult.ok(new MyHost(host.getInfo().getActivityName(), host.getStatus())))
                .orElseThrow(() -> new BusinessException(ErrorCode.FORBIDDEN));
    }
}
