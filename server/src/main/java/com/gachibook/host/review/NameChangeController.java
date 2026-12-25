package com.gachibook.host.review;

import com.gachibook.common.response.ApiResult;
import com.gachibook.common.security.AuthenticatedPrincipal;
import com.gachibook.host.profile.ActivityName;
import com.gachibook.host.profile.HostProfileView;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 호스트의 활동명 변경 요청 API (005 H-09, host-api 2장) */
@RestController
@RequestMapping("/api/host/activity-name-request")
public class NameChangeController {

    public record NameChangeForm(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @ActivityName.Valid String activityName) {
    }

    private final NameChangeService service;

    public NameChangeController(NameChangeService service) {
        this.service = service;
    }

    /** 활동명 변경 요청. 승인되기 전에는 지금 이름을 그대로 쓴다 */
    @PutMapping
    ApiResult<HostProfileView> requestActivityName(@AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody NameChangeForm form) {
        return ApiResult.ok(service.request(principal.id(), form.activityName()));
    }
}
