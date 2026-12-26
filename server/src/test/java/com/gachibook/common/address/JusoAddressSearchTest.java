package com.gachibook.common.address;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Import;

/** 실제 응답(2026-12-26)의 모양을 돌려주는 가짜 서버로 확인한다 (006 research R7) */
class JusoAddressSearchTest {

    private static final String ROAD = "경기도 성남시 분당구 불정로 6";
    private static final AddressProperties PROPERTIES = new AddressProperties("test-key");

    private final CountDownLatch finished = new CountDownLatch(1);
    private HttpServer server;
    private volatile int status = 200;
    private volatile boolean hang;
    private volatile boolean hangInBody;
    private volatile String response = found(2, juso("경기도 성남시 분당구 불정로 60", "13562", "4113510300", "경기도", "성남시 분당구"),
            juso(ROAD, "13561", "4113510300", "경기도", "성남시 분당구"));
    private volatile String path;
    private volatile String body;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            path = exchange.getRequestMethod() + " " + exchange.getRequestURI();
            body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            if (hang) {
                await();
            }
            byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "text/html; charset=UTF-8");
            exchange.sendResponseHeaders(status, bytes.length);
            if (hangInBody) {
                exchange.getResponseBody().write(bytes, 0, 10);
                exchange.getResponseBody().flush();
                await();
            }
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        finished.countDown();
        server.stop(0);
    }

    @Test
    void 검색어와_쪽을_본문으로_보내고_결과를_읽는다() {
        AddressSearch.Found result = search().search("불정로 6", 3);

        // 승인키가 접속 기록에 남지 않게 주소에는 아무것도 넣지 않음
        assertThat(path).isEqualTo("POST /addrlink/addrLinkApi.do");
        assertThat(Arrays.stream(body.split("&")).map(part -> URLDecoder.decode(part, StandardCharsets.UTF_8)))
                .containsExactlyInAnyOrder("confmKey=test-key", "currentPage=3", "countPerPage=10", "keyword=불정로 6",
                        "resultType=json");
        assertThat(result.totalElements()).isEqualTo(2);
        assertThat(result.items()).hasSize(2).last().isEqualTo(new AddressResult(ROAD, "지번 " + ROAD, "13561",
                "41135", "경기도", "성남시 분당구"));
    }

    @Test
    void 도로명주소가_똑같은_결과만_찾는다() {
        assertThat(search().find(ROAD)).map(AddressResult::zipCode).hasValue("13561");
        assertThat(search().find("경기도 성남시 분당구 불정로")).isEmpty();
    }

    @Test
    void 시군구가_없는_주소는_비운다() {
        response = found(1, juso("세종특별자치시 한누리대로 2130", "30151", "3611010300", "세종특별자치시", ""));

        assertThat(search().find("세종특별자치시 한누리대로 2130")).hasValueSatisfying(address -> {
            assertThat(address.regionCode()).isEqualTo("36110");
            assertThat(address.sigungu()).isNull();
        });
    }

    @Test
    void 결과가_없으면_비어_있다() {
        response = found(0);
        assertThat(search().search("없는 주소", 1)).isEqualTo(new AddressSearch.Found(List.of(), 0));

        response = "{\"results\":{\"common\":{\"errorCode\":\"0\",\"totalCount\":\"0\"},\"juso\":null}}";
        assertThat(search().find(ROAD)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"E0005", "E0006", "E0008", "E0009", "E0010", "E0011", "E0012", "E0013", "E0015"})
    void 검색어의_문제는_결과가_없는_것이다(String code) {
        response = error(code);

        assertThat(search().search("서울특별시", 1).items()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"-999", "E0001", "E0014", "E9999"})
    void 승인키나_서비스의_문제는_실패다(String code) {
        response = error(code);

        expectFailure(search());
    }

    @ParameterizedTest
    @ValueSource(ints = {400, 404, 500, 503})
    void 오류_응답은_실패다(int code) {
        status = code;

        expectFailure(search());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "<html>점검 중</html>", "{}", "{\"results\":{}}"})
    void 읽을_수_없는_응답도_실패다(String wrong) {
        response = wrong;

        expectFailure(search());
    }

    @Test
    void 정한_시간_안에_응답이_없으면_실패다() {
        hang = true;

        expectFailure(search(Duration.ofMillis(300)));
        assertThat(JusoAddressSearch.TIMEOUT).isEqualTo(Duration.ofSeconds(3));
    }

    @Test
    void 본문이_중간에_멈춰도_정한_시간에_끊는다() {
        hangInBody = true;
        long started = System.nanoTime();

        expectFailure(search(Duration.ofMillis(300)));

        assertThat(Duration.ofNanos(System.nanoTime() - started)).isLessThan(Duration.ofSeconds(5));
    }

    @Test
    void 연결하지_못해도_실패다() {
        JusoAddressSearch search = search();
        server.stop(0);

        expectFailure(search);
    }

    @Test
    void 승인키가_있어야_서버가_뜬다() {
        ApplicationContextRunner juso = new ApplicationContextRunner().withUserConfiguration(AddressUser.class)
                .withPropertyValues("gachibook.address.type=juso");

        juso.run(context -> assertThat(context).hasFailed());
        juso.withPropertyValues("gachibook.address.juso-api-key= ").run(context -> assertThat(context).hasFailed());
        juso.withPropertyValues("gachibook.address.juso-api-key=k")
                .run(context -> assertThat(context).hasSingleBean(JusoAddressSearch.class));
        assertThat(PROPERTIES.toString()).doesNotContain("test-key");
    }

    private JusoAddressSearch search() {
        return search(Duration.ofSeconds(5));
    }

    private JusoAddressSearch search(Duration timeout) {
        return new JusoAddressSearch(PROPERTIES, "http://localhost:" + server.getAddress().getPort(), timeout);
    }

    private static void expectFailure(AddressSearch search) {
        Throwable failure = catchThrowable(() -> search.find(ROAD));

        assertThat(failure).isInstanceOf(AddressSearchException.class);
        // 예외는 통째로 로그에 남으므로 승인키와 찾던 주소가 없어야 함
        StringWriter logged = new StringWriter();
        failure.printStackTrace(new PrintWriter(logged));
        assertThat(logged.toString()).doesNotContain("test-key", "불정로");
    }

    private static String juso(String road, String zip, String region, String sido, String sigungu) {
        return """
                {"roadAddr":"%1$s (정자동)","roadAddrPart1":"%1$s","jibunAddr":"지번 %1$s","zipNo":"%2$s","admCd":"%3$s",\
                "siNm":"%4$s","sggNm":"%5$s","rn":"불정로"}""".formatted(road, zip, region, sido, sigungu);
    }

    private static String found(int total, String... items) {
        return """
                {"results":{"common":{"errorCode":"0","errorMessage":"정상","totalCount":"%d","currentPage":"1"},\
                "juso":[%s]}}""".formatted(total, String.join(",", items));
    }

    // 실제 서비스처럼 찾던 주소를 되돌려 줘도 로그에 남지 않는지 함께 확인
    private static String error(String code) {
        return """
                {"results":{"common":{"errorCode":"%s","errorMessage":"%s test-key","totalCount":"0"},"juso":[]}}"""
                .formatted(code, ROAD);
    }

    private void await() {
        try {
            finished.await(20, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** 주소 검색을 쓰는 서비스를 대신하는 빈 */
    @Import({SampleAddressSearch.class, JusoAddressSearch.class})
    static class AddressUser {

        AddressUser(AddressSearch search) {
            assertThat(search).isNotNull();
        }
    }
}
