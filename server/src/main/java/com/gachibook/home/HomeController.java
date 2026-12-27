package com.gachibook.home;

import com.gachibook.common.response.ApiResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 손님 홈 API. 로그인 없이 부른다 (010 C-01, home-api 1장) */
@RestController
@RequestMapping("/api/home")
public class HomeController {

    private final HomeService service;

    public HomeController(HomeService service) {
        this.service = service;
    }

    /** 홈 조회 */
    @GetMapping
    ApiResult<Home> getHome() {
        return ApiResult.ok(service.get());
    }
}
