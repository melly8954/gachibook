package com.gachibook.support;

import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.common.response.ApiResult;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.common.security.AuthenticatedPrincipal;
import com.gachibook.common.security.Ownership;
import com.gachibook.common.security.PrincipalType;
import com.gachibook.common.security.PublicApi;
import com.gachibook.common.security.PublicApis;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/** 권한과 오류 응답을 확인하는 시험용 API. 테스트 코드에만 둔다 */
// 자동 등록에서 빼지 않으면 커밋하는 API 명세에 시험용 API가 섞임
@TestComponent
@RestController
public class ProbeController {

    /** 시험용 소유 데이터의 주인. 열쇠는 데이터 ID, 값은 회원 ID */
    private static final Map<Long, Long> OWNERS = Map.of(100L, 5L);

    public record Row(@NotBlank String title) {
    }

    public record Form(String secret, @Valid List<Row> rows) {
    }

    public record Time(Instant at) {
    }

    @GetMapping({"/api/probe/me", "/api/host/probe", "/api/admin/probe", "/outside"})
    ApiResult<String> me(@AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(principal.type() + "-" + principal.id());
    }

    @GetMapping("/api/probe/async")
    Callable<ApiResult<Void>> async() {
        return ApiResult::ok;
    }

    @GetMapping("/api/admin/probe/operations")
    @PreAuthorize("hasRole('OPERATIONS')")
    ApiResult<Void> operationsOnly() {
        return ApiResult.ok();
    }

    @GetMapping("/api/probe/public")
    ApiResult<String> open(HttpServletRequest request) {
        return ApiResult.ok(request.getRemoteAddr());
    }

    @GetMapping("/files/probe")
    String file() {
        return "file";
    }

    @GetMapping("/api/probe/owned/{id}")
    ApiResult<Long> owned(@PathVariable long id, @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        Long owner = OWNERS.get(id);
        if (owner == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        Ownership.requireOwner(principal, PrincipalType.MEMBER, owner);
        return ApiResult.ok(id);
    }

    @GetMapping("/api/probe/time")
    ApiResult<Time> time(@RequestParam(required = false) Long at) {
        return ApiResult.ok(new Time(Instant.parse("2026-12-20T05:00:00Z")));
    }

    @DeleteMapping("/api/probe")
    ApiResult<Void> delete() {
        return ApiResult.ok();
    }

    @PostMapping("/api/probe")
    ApiResult<Void> create(@Valid @RequestBody Form form) {
        return ApiResult.ok();
    }

    @GetMapping("/api/probe/list")
    ApiResult<PageResponse<String>> list(PageQuery query) {
        var pageable = query.toPageable(Set.of("createdAt"), Sort.by("createdAt"));
        return ApiResult.ok(PageResponse.from(new PageImpl<>(List.of("a"), pageable, 11)));
    }

    @PostMapping("/api/probe/upload")
    ApiResult<Long> upload(@RequestParam MultipartFile file) {
        return ApiResult.ok(file.getSize());
    }

    @GetMapping("/api/probe/status")
    ApiResult<Void> status() {
        throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT);
    }

    @GetMapping("/api/probe/processed")
    ApiResult<Void> processed() {
        throw new BusinessException(ErrorCode.ALREADY_PROCESSED, ErrorCode.ALREADY_PROCESSED.defaultMessage(),
                Map.of("currentStatus", "APPROVED"));
    }

    @GetMapping("/api/probe/boom")
    ApiResult<Void> boom() {
        throw new IllegalStateException("내부 사정");
    }

    // 컨트롤러를 등록하면 함께 등록됨
    @TestConfiguration(proxyBeanMethods = false)
    static class Config {

        @Bean
        @Primary
        PublicApis probePublicApis() {
            return new PublicApis(List.of(new PublicApi(HttpMethod.GET, "/api/probe/public")));
        }

        /** 컨트롤러에 닿기 전에 나는 오류를 만든다 */
        @Bean
        OncePerRequestFilter probeFilter() {
            return new OncePerRequestFilter() {
                @Override
                protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                        FilterChain chain) throws ServletException, IOException {
                    if (request.getRequestURI().endsWith("/filter-boom")) {
                        throw new IllegalStateException("내부 사정");
                    }
                    if ("parts-in-filter".equals(request.getQueryString())) {
                        request.getParts();
                    }
                    chain.doFilter(request, response);
                }
            };
        }
    }
}
