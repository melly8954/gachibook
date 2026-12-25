package com.gachibook.host.profile;

import com.gachibook.common.response.ApiResult;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.common.security.AuthenticatedPrincipal;
import com.gachibook.host.suspension.HostSuspensionRepository;
import com.gachibook.host.suspension.SuspensionAction;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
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
            HostStatus status,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"object", "null"},
                    description = "정지 중일 때만 있음") Suspension suspension) {
    }

    public record Suspension(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String reason,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant suspendedAt) {
    }

    private final HostRepository hosts;
    private final HostSuspensionRepository suspensions;

    public HostCenterController(HostRepository hosts, HostSuspensionRepository suspensions) {
        this.hosts = hosts;
        this.suspensions = suspensions;
    }

    /** 활동명과 정지 상태 조회 */
    @GetMapping
    ApiResult<MyHost> getMyHost(@AuthenticationPrincipal AuthenticatedPrincipal principal) {
        // 권한을 확인한 뒤 이 조회 전에 그만둔 경우도 호스트가 아닌 것으로 답함
        return hosts.findByMemberId(principal.id()).filter(Host::isWorking)
                .map(host -> ApiResult.ok(new MyHost(host.getInfo().getActivityName(), host.getStatus(),
                        suspensionOf(host))))
                .orElseThrow(() -> new BusinessException(ErrorCode.FORBIDDEN));
    }

    // 같은 사유를 두 곳에 두지 않으려고 마지막 정지 이력에서 읽음 (005 research R7)
    private Suspension suspensionOf(Host host) {
        if (host.getStatus() != HostStatus.SUSPENDED) {
            return null;
        }
        return suspensions.findFirstByMemberIdAndActionOrderByIdDesc(host.getMemberId(), SuspensionAction.SUSPENDED)
                .map(last -> new Suspension(last.getReason(), last.getCreatedAt())).orElseThrow();
    }
}
