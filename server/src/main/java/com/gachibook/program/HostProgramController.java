package com.gachibook.program;

import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.common.response.ApiResult;
import com.gachibook.common.security.AuthenticatedPrincipal;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springdoc.core.annotations.ParameterObject;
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

/** 호스트의 프로그램 관리 API (006 H-03, H-04, program-api 1장) */
@RestController
@RequestMapping("/api/host/programs")
public class HostProgramController {

    public record ProgramPublicationForm(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
            @NotNull(message = "화면에서 본 버전이 필요해요.") Long version) {
    }

    private final ProgramService service;
    private final ProgramPublication publication;
    private final ProgramCopy copy;
    private final ProgramDeletion deletion;
    private final ProgramQuery query;

    public HostProgramController(ProgramService service, ProgramPublication publication, ProgramCopy copy,
            ProgramDeletion deletion, ProgramQuery query) {
        this.service = service;
        this.publication = publication;
        this.copy = copy;
        this.deletion = deletion;
        this.query = query;
    }

    /** 자기 프로그램 목록 조회 */
    @GetMapping
    ApiResult<PageResponse<ProgramSummary>> getHostPrograms(@AuthenticationPrincipal AuthenticatedPrincipal principal,
            @ParameterObject ProgramQuery.Condition condition, @ParameterObject PageQuery page) {
        return ApiResult.ok(query.find(principal.id(), condition, page));
    }

    /** 작성 중 프로그램 등록 */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ApiResult<ProgramDetail> createProgram(@AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody ProgramForm form) {
        return ApiResult.ok(service.create(principal.id(), form));
    }

    /** 프로그램 상세 조회 */
    @GetMapping("/{id}")
    ApiResult<ProgramDetail> getHostProgram(@AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable long id) {
        return ApiResult.ok(query.get(principal.id(), id));
    }

    /** 내용 전체의 수정 */
    @PutMapping("/{id}")
    ApiResult<ProgramDetail> updateProgram(@AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable long id, @Valid @RequestBody ProgramForm form) {
        return ApiResult.ok(service.update(principal.id(), id, form));
    }

    /** 공개 */
    @PostMapping("/{id}/publication")
    ApiResult<ProgramDetail> publishProgram(@AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable long id, @Valid @RequestBody ProgramPublicationForm form) {
        return ApiResult.ok(publication.publish(principal.id(), id, form.version()));
    }

    /** 비공개로 바꾸기 */
    @PostMapping("/{id}/unpublication")
    ApiResult<ProgramDetail> unpublishProgram(@AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable long id) {
        return ApiResult.ok(publication.unpublish(principal.id(), id));
    }

    /** 같은 내용의 작성 중 프로그램 만들기 */
    @PostMapping("/{id}/copy")
    @ResponseStatus(HttpStatus.CREATED)
    ApiResult<ProgramDetail> copyProgram(@AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable long id) {
        return ApiResult.ok(copy.copy(principal.id(), id));
    }

    /** 삭제 */
    @DeleteMapping("/{id}")
    ApiResult<Void> deleteProgram(@AuthenticationPrincipal AuthenticatedPrincipal principal, @PathVariable long id,
            @RequestParam long version) {
        deletion.delete(principal.id(), id, version);
        return ApiResult.ok();
    }
}
