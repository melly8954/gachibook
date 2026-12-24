package com.gachibook.terms;

import com.gachibook.common.response.ApiResult;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Arrays;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** 손님의 약관 조회 API (003 api 1장, C-15) */
@RestController
public class TermsController {

    private final TermsService service;

    public TermsController(TermsService service) {
        this.service = service;
    }

    /** 현재 버전과 시행 예정 버전 조회 */
    // 없는 종류는 없는 화면(E-01)이어야 하는데 enum으로 받으면 공통 처리가 400으로 답하므로 문자열로 받음
    @GetMapping("/api/terms/{type}")
    ApiResult<PublicTerms> getTerms(
            @Parameter(schema = @Schema(implementation = TermsType.class)) @PathVariable String type) {
        TermsType found = Arrays.stream(TermsType.values()).filter(value -> value.name().equals(type)).findFirst()
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        return ApiResult.ok(service.getPublic(found));
    }
}
