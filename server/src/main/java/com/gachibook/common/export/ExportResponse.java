package com.gachibook.common.export;

import java.nio.charset.StandardCharsets;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/** 래퍼 없이 파일로 답하는 응답 (011 operations-api 4장) */
public final class ExportResponse {

    /** 엑셀 파일의 형식 */
    public static final String EXCEL = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private static final String PASSWORD_HEADER = "X-File-Password";

    private ExportResponse() {
    }

    public static ResponseEntity<Resource> of(ExportedFile file) {
        ResponseEntity.BodyBuilder response = ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(EXCEL))
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(file.name(), StandardCharsets.UTF_8).build().toString());
        if (file.password() != null) {
            response.header(PASSWORD_HEADER, file.password());
        }
        return response.body(new ByteArrayResource(file.content()));
    }
}
