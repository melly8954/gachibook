package com.gachibook.common.address;

import com.gachibook.common.paging.PageResponse;
import com.gachibook.common.response.ApiResult;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 호스트의 주소 검색 API (006 H-04, program-api 3장) */
@RestController
@RequestMapping("/api/host/addresses")
public class HostAddressController {

    private static final String QUERY_LENGTH = "검색어는 2~80자로 입력해 주세요.";

    /** 검색 조건. 검색어는 앞뒤 공백을 뺀다 */
    public record AddressQuery(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
            @NotNull(message = QUERY_LENGTH) @Size(min = 2, max = 80, message = QUERY_LENGTH) String query,
            @Schema(description = "1부터 센다. 생략하면 1") @Min(value = 1, message = "페이지는 1부터 시작해요.") Integer page) {

        public AddressQuery {
            query = query == null ? null : query.strip();
            page = page == null ? 1 : page;
        }
    }

    /** 고를 수 있는 주소 */
    public record AddressItem(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "저장 요청에 그대로 넣는다")
            String roadAddress,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String jibunAddress,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String zipCode) {
    }

    private final AddressSearch addresses;

    public HostAddressController(AddressSearch addresses) {
        this.addresses = addresses;
    }

    /** 도로명주소 검색. 한 쪽은 10개다 */
    @GetMapping
    ApiResult<PageResponse<AddressItem>> searchAddresses(@Valid @ParameterObject AddressQuery condition) {
        AddressSearch.Found found = addresses.search(condition.query(), condition.page());
        return ApiResult.ok(PageResponse.from(new PageImpl<>(
                found.items().stream().map(address -> new AddressItem(address.roadAddress(), address.jibunAddress(),
                        address.zipCode())).toList(),
                PageRequest.of(condition.page() - 1, AddressSearch.PAGE_SIZE), found.totalElements())));
    }
}
