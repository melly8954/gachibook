package com.gachibook.home.recommend;

import com.gachibook.common.persistence.OrderChange;
import com.gachibook.common.response.ApiResult;
import com.gachibook.common.security.AuthenticatedPrincipal;
import com.gachibook.common.security.CmsOnly;
import com.gachibook.home.recommend.RecommendationList.Recommendation;
import jakarta.validation.Valid;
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

/** 추천 프로그램 관리 API (010 A-17, home-api 3장) */
@RestController
@RequestMapping("/api/admin/recommended-programs")
@CmsOnly
public class AdminRecommendationController {

    private final RecommendationService service;
    private final RecommendationQuery query;

    public AdminRecommendationController(RecommendationService service, RecommendationQuery query) {
        this.service = service;
        this.query = query;
    }

    /** 전체 조회 */
    @GetMapping
    ApiResult<RecommendationList> getRecommendations() {
        return ApiResult.ok(query.findAll());
    }

    /** 맨 뒤에 추가 */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ApiResult<Recommendation> createRecommendation(@Valid @RequestBody RecommendationCreateForm form,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.create(form, principal.id()));
    }

    /** 노출 기간 수정 */
    @PutMapping("/{id}")
    ApiResult<RecommendationList> updateRecommendation(@PathVariable long id,
            @Valid @RequestBody RecommendationUpdateForm form,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.updatePeriod(id, form, principal.id()));
    }

    /** 전체 순서 바꾸기 */
    @PutMapping("/order")
    ApiResult<RecommendationList> reorderRecommendations(@Valid @RequestBody OrderChange change,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ApiResult.ok(service.reorder(change, principal.id()));
    }

    /** 추천에서 빼기 */
    @DeleteMapping("/{id}")
    ApiResult<Void> deleteRecommendation(@PathVariable long id, @RequestParam long version,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        service.delete(id, version, principal.id());
        return ApiResult.ok();
    }
}
