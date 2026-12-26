package com.gachibook.program.schedule;

import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.common.response.ApiResult;
import com.gachibook.common.security.AuthenticatedPrincipal;
import com.gachibook.host.profile.TextLength;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 호스트의 일정 관리 API (006 H-05, H-06, program-api 2장) */
@RestController
@RequestMapping("/api/host/programs/{programId}/schedules")
public class HostScheduleController {

    private static final String VERSION_REQUIRED = "화면에서 본 버전이 필요해요.";

    public record ScheduleCapacityForm(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
            @NotNull(message = ScheduleForm.CAPACITY_MIN) @Min(value = 1, message = ScheduleForm.CAPACITY_MIN)
            Integer capacity,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
            @NotNull(message = VERSION_REQUIRED) Long version) {
    }

    public record ScheduleCancellationForm(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "예약한 손님에게 그대로 보인다")
            @TextLength(max = ProgramSchedule.REASON_MAX_LENGTH, message = "취소 사유는 1~500자로 입력해 주세요.")
            String reason,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
            @NotNull(message = VERSION_REQUIRED) Long version) {
    }

    private final ScheduleService service;
    private final ScheduleQuery query;

    public HostScheduleController(ScheduleService service, ScheduleQuery query) {
        this.service = service;
        this.query = query;
    }

    /** 일정 목록 조회. 정렬은 탭마다 정해져 있다 */
    @GetMapping
    ApiResult<PageResponse<ScheduleDetail>> getSchedules(
            @AuthenticationPrincipal AuthenticatedPrincipal principal, @PathVariable long programId,
            @RequestParam(defaultValue = "UPCOMING") ScheduleQuery.Tab tab,
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
        return ApiResult.ok(query.find(principal.id(), programId, tab, new PageQuery(page, size, null)));
    }

    /** 일정 등록 */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ApiResult<ScheduleDetail> createSchedule(@AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable long programId, @Valid @RequestBody ScheduleForm form) {
        return ApiResult.ok(service.create(principal.id(), programId, form));
    }

    /** 일정 조회 */
    @GetMapping("/{id}")
    ApiResult<ScheduleDetail> getSchedule(@AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable long programId, @PathVariable long id) {
        return ApiResult.ok(query.get(principal.id(), programId, id));
    }

    /** 일정 수정 */
    @PutMapping("/{id}")
    ApiResult<ScheduleDetail> updateSchedule(@AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable long programId, @PathVariable long id, @Valid @RequestBody ScheduleForm form) {
        return ApiResult.ok(service.update(principal.id(), programId, id, form));
    }

    /** 정원 변경 */
    @PutMapping("/{id}/capacity")
    ApiResult<ScheduleDetail> changeScheduleCapacity(@AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable long programId, @PathVariable long id, @Valid @RequestBody ScheduleCapacityForm form) {
        return ApiResult.ok(
                service.changeCapacity(principal.id(), programId, id, form.capacity(), form.version()));
    }

    /** 일정 취소 */
    @PostMapping("/{id}/cancellation")
    ApiResult<ScheduleDetail> cancelSchedule(@AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable long programId, @PathVariable long id, @Valid @RequestBody ScheduleCancellationForm form) {
        return ApiResult.ok(service.cancel(principal.id(), programId, id, form.reason(), form.version()));
    }

    /** 일정 삭제 */
    @DeleteMapping("/{id}")
    ApiResult<Void> deleteSchedule(@AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable long programId, @PathVariable long id, @RequestParam long version) {
        service.delete(principal.id(), programId, id, version);
        return ApiResult.ok();
    }
}
