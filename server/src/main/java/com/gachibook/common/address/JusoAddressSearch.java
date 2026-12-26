package com.gachibook.common.address;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** 행정안전부 도로명주소 검색 API로 찾는 구현 (006 research R7) */
@Component
@ConditionalOnProperty(name = "gachibook.address.type", havingValue = "juso")
@EnableConfigurationProperties(AddressProperties.class)
class JusoAddressSearch implements AddressSearch {

    /** 연결과 응답을 합친 시간 */
    static final Duration TIMEOUT = Duration.ofSeconds(3);
    private static final String JUSO = "https://business.juso.go.kr";
    private static final String OK = "0";

    // 시도명만 넣거나 숫자만 넣는 등 검색어를 바꾸면 풀리는 오류
    private static final Set<String> QUERY_ERRORS =
            Set.of("E0005", "E0006", "E0008", "E0009", "E0010", "E0011", "E0012", "E0013", "E0015");

    private static final int REGION_CODE_LENGTH = 5;

    record Response(Results results) {
    }

    record Results(Common common, List<Juso> juso) {
    }

    record Common(String errorCode, long totalCount) {
    }

    /** @param roadAddrPart1 괄호 속 참고 항목을 뺀 도로명주소 */
    record Juso(String roadAddrPart1, String jibunAddr, String zipNo, String admCd, String siNm, String sggNm) {

        AddressResult toResult() {
            return new AddressResult(roadAddrPart1, jibunAddr, zipNo, admCd.substring(0, REGION_CODE_LENGTH), siNm,
                    StringUtils.hasText(sggNm) ? sggNm : null);
        }
    }

    private final RestClient client;
    private final String key;

    @Autowired
    JusoAddressSearch(AddressProperties properties) {
        this(properties, JUSO, TIMEOUT);
    }

    JusoAddressSearch(AddressProperties properties, String baseUrl, Duration timeout) {
        if (!StringUtils.hasText(properties.jusoApiKey())) {
            throw new IllegalStateException("환경 변수 JUSO_API_KEY를 넣어야 한다");
        }
        this.key = properties.jusoApiKey();
        var requests = new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(timeout).build());
        requests.setReadTimeout(timeout);
        this.client = RestClient.builder().baseUrl(baseUrl).requestFactory(requests).build();
    }

    @Override
    public Found search(String query, int page) {
        Results results = call(query, page);
        String error = results.common().errorCode();
        if (QUERY_ERRORS.contains(error)) {
            return new Found(List.of(), 0);
        }
        if (!OK.equals(error)) {
            // 오류 문장에 무엇이 들어올지 알 수 없어 코드만 남김
            throw new AddressSearchException("도로명주소 검색이 거절됨: " + error);
        }
        List<Juso> found = results.juso() == null ? List.of() : results.juso();
        return new Found(found.stream().map(Juso::toResult).toList(), results.common().totalCount());
    }

    @Override
    public Optional<AddressResult> find(String roadAddress) {
        return search(roadAddress, 1).items().stream()
                .filter(address -> address.roadAddress().equals(roadAddress)).findFirst();
    }

    private Results call(String query, int page) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("confmKey", key);
        form.add("currentPage", Integer.toString(page));
        form.add("countPerPage", Integer.toString(PAGE_SIZE));
        form.add("keyword", query);
        form.add("resultType", "json");
        Response response;
        try {
            // 승인키가 주소에 남지 않게 본문으로 보냄
            byte[] body = client.post().uri("/addrlink/addrLinkApi.do")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().body(byte[].class);
            response = body == null ? null : JsonMapper.shared().readValue(body, Response.class);
        } catch (RestClientException | JacksonException e) {
            // 원래 예외의 문장에 응답 본문이 들어 있을 수 있어 종류만 남김
            throw new AddressSearchException("도로명주소 검색에 실패함: " + e.getClass().getSimpleName());
        }
        if (response == null || response.results() == null || response.results().common() == null) {
            throw new AddressSearchException("도로명주소 검색의 응답을 읽지 못함");
        }
        return response.results();
    }
}
