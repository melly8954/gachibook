package com.gachibook.support;

import com.gachibook.audit.ClientAddress;
import com.gachibook.common.response.ApiResult;
import com.gachibook.common.security.AnyOperator;
import com.gachibook.common.security.BackofficeOnly;
import com.gachibook.common.security.CmsOnly;
import com.gachibook.common.security.SuperAdminOnly;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** 역할 표시를 하나씩 단 시험용 API. 테스트 코드에만 둔다 */
@TestComponent
@RestController
public class OperatorProbeController {

    @AnyOperator
    @GetMapping("/api/admin/probe/any")
    ApiResult<Void> any() {
        return ApiResult.ok();
    }

    @BackofficeOnly
    @GetMapping("/api/admin/probe/backoffice")
    ApiResult<Void> backoffice() {
        return ApiResult.ok();
    }

    @CmsOnly
    @GetMapping("/api/admin/probe/cms")
    ApiResult<Void> cms() {
        return ApiResult.ok();
    }

    @SuperAdminOnly
    @GetMapping("/api/admin/probe/system")
    ApiResult<Void> system() {
        return ApiResult.ok();
    }

    @AnyOperator
    @GetMapping("/api/admin/probe/client-address")
    ApiResult<String> clientAddress() {
        return ApiResult.ok(ClientAddress.current());
    }
}
