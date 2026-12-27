package com.gachibook.program.admin;

import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.common.response.ApiResult;
import com.gachibook.common.security.AuthenticatedPrincipal;
import com.gachibook.common.security.BackofficeOnly;
import com.gachibook.host.profile.TextLength;
import com.gachibook.program.Program;
import com.gachibook.program.ProgramHiding;
import com.gachibook.program.schedule.ScheduleDetail;
import com.gachibook.program.schedule.ScheduleQuery;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 운영자의 프로그램 조회와 비공개 API (011 A-10, A-11, operations-api 2장) */
@RestController
@RequestMapping("/api/admin/programs")
@BackofficeOnly
public class AdminProgramController {

    public record ProgramHidingForm(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "호스트 센터에 그대로 보인다")
            @TextLength(max = Program.OPERATOR_HIDDEN_REASON_MAX_LENGTH, message = "비공개 사유는 1~500자로 입력해 주십시오.")
            String reason) {
    }

    private final AdminProgramQuery query;
    private final ScheduleQuery schedules;
    private final ProgramHiding hiding;

    public AdminProgramController(AdminProgramQuery query, ScheduleQuery schedules, ProgramHiding hiding) {
        this.query = query;
        this.schedules = schedules;
        this.hiding = hiding;
    }

    /** 프로그램 목록 조회 */
    @GetMapping
    ApiResult<PageResponse<AdminProgramItem>> getAdminPrograms(
            @ParameterObject AdminProgramQuery.Condition condition, @ParameterObject PageQuery page) {
        return ApiResult.ok(query.find(condition, page));
    }

    /** 목록의 조건에서 고를 값 조회 */
    @GetMapping("/filter-options")
    ApiResult<AdminProgramFilterOptions> getAdminProgramFilterOptions() {
        return ApiResult.ok(query.getFilterOptions());
    }

    /** 프로그램 상세 조회 */
    @GetMapping("/{id}")
    ApiResult<AdminProgramDetail> getAdminProgram(@PathVariable long id) {
        return ApiResult.ok(query.get(id));
    }

    /** 프로그램의 일정 목록 조회. 정렬은 탭마다 정해져 있다 */
    @GetMapping("/{id}/schedules")
    ApiResult<PageResponse<ScheduleDetail>> getAdminProgramSchedules(@PathVariable long id,
            @RequestParam(defaultValue = "UPCOMING") ScheduleQuery.Tab tab,
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
        return ApiResult.ok(schedules.findForOperator(id, tab, new PageQuery(page, size, null)));
    }

    /** 운영자 비공개 */
    @PostMapping("/{id}/hiding")
    ApiResult<Void> hideProgram(@PathVariable long id, @Valid @RequestBody ProgramHidingForm form,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        hiding.hide(id, form.reason(), principal.id());
        return ApiResult.ok(null);
    }

    /** 운영자 비공개 해제 */
    @PostMapping("/{id}/hiding-release")
    ApiResult<Void> releaseProgramHiding(@PathVariable long id,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        hiding.release(id, principal.id());
        return ApiResult.ok(null);
    }
}
