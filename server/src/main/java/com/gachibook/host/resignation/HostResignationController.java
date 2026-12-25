package com.gachibook.host.resignation;

import com.gachibook.common.response.ApiResult;
import com.gachibook.common.security.AuthenticatedPrincipal;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 호스트 그만두기 API (005 H-09, host-api 2장) */
@RestController
@RequestMapping("/api/host/resignation")
public class HostResignationController {

    public record HostResignation(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "비어 있으면 그만둘 수 있다")
            List<ResignBlockReason> blockedReasons) {
    }

    private final HostResignationService service;

    public HostResignationController(HostResignationService service) {
        this.service = service;
    }

    /** 그만둘 수 없는 이유 조회 */
    @GetMapping
    ApiResult<HostResignation> getHostResignation(@AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(new HostResignation(service.findBlockReasons(principal.id())));
    }

    /** 그만두기. 손님으로는 계속 쓸 수 있다 */
    @PostMapping
    ApiResult<Void> resignHost(@AuthenticationPrincipal AuthenticatedPrincipal principal) {
        service.resign(principal.id());
        return ApiResult.ok(null);
    }
}
