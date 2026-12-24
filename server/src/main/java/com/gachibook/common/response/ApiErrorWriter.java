package com.gachibook.common.response;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** 컨트롤러 밖(필터, Spring Security)에서 공통 오류 응답을 쓰는 도구 */
@Component
public class ApiErrorWriter {

    private final JsonMapper json;

    public ApiErrorWriter(JsonMapper json) {
        this.json = json;
    }

    /** 오류 코드의 기본 상태와 문장으로 응답 */
    public void write(HttpServletRequest request, HttpServletResponse response, ErrorCode code) throws IOException {
        byte[] body = json.writeValueAsBytes(ApiErrorResponses.forRequest(request).of(code).getBody());
        response.setStatus(code.status().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setContentLength(body.length);
        response.getOutputStream().write(body);
    }
}
