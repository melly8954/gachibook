package com.gachibook.image;

import com.gachibook.common.response.ApiResult;
import com.gachibook.common.security.AuthenticatedPrincipal;
import com.gachibook.common.security.CmsOnly;
import jakarta.validation.Valid;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 운영자의 배너·공지 사진 올리기 API (001 api-common 5장) */
@RestController
public class AdminImageController {

    private final ImageUploadService service;

    public AdminImageController(ImageUploadService service) {
        this.service = service;
    }

    /** 사진 한 장 올리기 */
    // 배너와 공지는 CMS 메뉴 (002 FR-001)
    @CmsOnly
    @PostMapping(path = "/api/admin/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    ApiResult<UploadedImage> uploadAdminImage(@Valid @ModelAttribute ImageUploadForm form,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) throws IOException {
        return ApiResult.ok(service.upload(form.file().getBytes(), form.purpose(), principal));
    }
}
