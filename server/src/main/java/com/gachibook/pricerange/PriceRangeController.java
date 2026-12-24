package com.gachibook.pricerange;

import com.gachibook.common.response.ApiResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** 손님의 가격 구간 조회 API (003 api 1장) */
@RestController
public class PriceRangeController {

    private final PriceRangeService service;

    public PriceRangeController(PriceRangeService service) {
        this.service = service;
    }

    /** 가격 구간을 표시 순서대로 조회 */
    @GetMapping("/api/price-ranges")
    ApiResult<PublicPriceRangeList> getPriceRanges() {
        return ApiResult.ok(service.getPublic());
    }
}
