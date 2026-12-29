package com.gachibook.common.security;

import java.util.List;
import org.springframework.http.HttpMethod;

/**
 * 로그인 없이 여는 API의 전체 목록
 *
 * <p>공개 API는 여기에만 적는다. 그 API를 만드는 spec이 근거 번호를 주석으로 달아 한 줄씩 더한다.
 * 손님 API는 001 FR-023의 범위(조회, 가입·로그인) 안에서만, 관리자 API는 운영자 로그인 단계(002)만 연다.
 */
public record PublicApis(List<PublicApi> apis) {

    static final PublicApis ALL = new PublicApis(List.of(
            // 001 FR-023의 조회: 카테고리(003 FR-001), 가격 구간(003 FR-003), 약관(003 FR-002)
            new PublicApi(HttpMethod.GET, "/api/categories"),
            new PublicApi(HttpMethod.GET, "/api/price-ranges"),
            new PublicApi(HttpMethod.GET, "/api/terms/{type}"),
            // 001 FR-023의 조회: 프로그램 탐색 007 FR-001 (program-search-api)
            new PublicApi(HttpMethod.GET, "/api/programs"),
            new PublicApi(HttpMethod.GET, "/api/programs/{id}"),
            new PublicApi(HttpMethod.GET, "/api/program-regions"),
            new PublicApi(HttpMethod.GET, "/api/program-hosts"),
            // 001 FR-023의 조회: 홈 010 FR-004, 공지 010 FR-003 (home-api 1장)
            new PublicApi(HttpMethod.GET, "/api/home"),
            new PublicApi(HttpMethod.GET, "/api/notices"),
            new PublicApi(HttpMethod.GET, "/api/notices/{id}"),
            // 001 FR-023의 가입·로그인: 004 FR-001 (member-api 2장)
            new PublicApi(HttpMethod.POST, "/api/auth/email-codes"),
            new PublicApi(HttpMethod.POST, "/api/auth/email-codes/verify"),
            new PublicApi(HttpMethod.POST, "/api/auth/signup"),
            new PublicApi(HttpMethod.POST, "/api/auth/login"),
            new PublicApi(HttpMethod.POST, "/api/auth/withdrawal-cancellation"),
            new PublicApi(HttpMethod.POST, "/api/auth/refresh"),
            new PublicApi(HttpMethod.POST, "/api/auth/logout"),
            // 001 FR-023의 계정 시작: 004 FR-002
            new PublicApi(HttpMethod.POST, "/api/auth/password-resets"),
            new PublicApi(HttpMethod.POST, "/api/auth/password-resets/verify"),
            new PublicApi(HttpMethod.POST, "/api/auth/password-resets/confirm"),
            // 002 FR-004, FR-005: 운영자 로그인 단계. 로그인 기록의 단계는 각 API가 확인한다 (operator-api 1장)
            new PublicApi(HttpMethod.POST, "/api/admin/auth/login"),
            new PublicApi(HttpMethod.GET, "/api/admin/auth/session"),
            new PublicApi(HttpMethod.POST, "/api/admin/auth/otp"),
            new PublicApi(HttpMethod.POST, "/api/admin/auth/password"),
            new PublicApi(HttpMethod.POST, "/api/admin/auth/otp-enrollment"),
            new PublicApi(HttpMethod.POST, "/api/admin/auth/otp-enrollment/confirm"),
            new PublicApi(HttpMethod.POST, "/api/admin/auth/refresh"),
            new PublicApi(HttpMethod.POST, "/api/admin/auth/logout")));

    public PublicApis {
        apis = List.copyOf(apis);
    }
}
