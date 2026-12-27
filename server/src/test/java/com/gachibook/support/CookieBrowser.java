package com.gachibook.support;

import java.net.HttpCookie;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** 서버가 준 쿠키를 저장하고 경로에 맞는 것만 다시 보내는 브라우저. CSRF 쿠키는 헤더로도 보낸다 */
public class CookieBrowser {

    private static final String CSRF_COOKIE = "XSRF-TOKEN";

    private final HttpTestBase http;
    private final Map<String, HttpCookie> cookies = new HashMap<>();
    private boolean csrf = true;

    public CookieBrowser(HttpTestBase http) {
        this.http = http;
    }

    protected void stopSendingCsrf() {
        csrf = false;
    }

    protected void copyCookiesFrom(CookieBrowser other) {
        cookies.putAll(other.cookies);
    }

    protected void addCookie(String name, String value, String path) {
        HttpCookie cookie = new HttpCookie(name, value);
        cookie.setPath(path);
        store(cookie);
    }

    public HttpResponse<String> get(String path) throws Exception {
        return call("GET", path, null);
    }

    public HttpResponse<String> post(String path, String body) throws Exception {
        return post(path, body, HttpResponse.BodyHandlers.ofString());
    }

    /** 파일로 답하는 API 호출 */
    public HttpResponse<byte[]> postForFile(String path, String body) throws Exception {
        return post(path, body, HttpResponse.BodyHandlers.ofByteArray());
    }

    private <T> HttpResponse<T> post(String path, String body, HttpResponse.BodyHandler<T> reader) throws Exception {
        // 웹처럼 처음에 CSRF 쿠키를 받아 둠
        if (csrf && !cookies.containsKey(CSRF_COOKIE)) {
            get("/api/categories");
        }
        return call("POST", path, body, reader);
    }

    public HttpResponse<String> put(String path, String body) throws Exception {
        return call("PUT", path, body);
    }

    public HttpResponse<String> delete(String path) throws Exception {
        return call("DELETE", path, null);
    }

    private HttpResponse<String> call(String method, String path, String body) throws Exception {
        return call(method, path, body, HttpResponse.BodyHandlers.ofString());
    }

    private <T> HttpResponse<T> call(String method, String path, String body, HttpResponse.BodyHandler<T> reader)
            throws Exception {
        HttpResponse<T> response = http.send(method, path, request -> {
            String cookie = cookies.values().stream().filter(c -> covers(c.getPath(), path))
                    .map(c -> c.getName() + "=" + c.getValue()).collect(Collectors.joining("; "));
            if (!cookie.isEmpty()) {
                request.header("Cookie", cookie);
            }
            if (csrf && cookies.containsKey(CSRF_COOKIE)) {
                request.header("X-XSRF-TOKEN", cookies.get(CSRF_COOKIE).getValue());
            }
            if (body != null) {
                request.header("Content-Type", "application/json")
                        .method(method, HttpRequest.BodyPublishers.ofString(body));
            }
            return request;
        }, reader);
        response.headers().allValues("Set-Cookie").stream().flatMap(c -> HttpCookie.parse(c).stream())
                .forEach(this::store);
        return response;
    }

    private void store(HttpCookie cookie) {
        if (cookie.getMaxAge() == 0) {
            cookies.remove(cookie.getName());
        } else {
            cookies.put(cookie.getName(), cookie);
        }
    }

    private static boolean covers(String cookiePath, String path) {
        return (path + "/").startsWith(cookiePath.endsWith("/") ? cookiePath : cookiePath + "/");
    }

    public Set<String> cookieNames() {
        return Set.copyOf(cookies.keySet());
    }

    public String cookie(String name) {
        return cookies.get(name).getValue();
    }
}
