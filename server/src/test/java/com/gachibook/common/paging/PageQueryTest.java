package com.gachibook.common.paging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.gachibook.common.response.ApiError;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

class PageQueryTest {

    private static final Set<String> ALLOWED = Set.of("createdAt", "title");
    private static final Sort DEFAULT_SORT = Sort.by("createdAt").descending();

    @Test
    void 생략하면_첫_페이지_10개와_기본_정렬이다() {
        Pageable pageable = new PageQuery(null, null, null).toPageable(ALLOWED, DEFAULT_SORT);

        assertThat(pageable.getPageNumber()).isZero();
        assertThat(pageable.getPageSize()).isEqualTo(11);
        assertThat(pageable.getSort()).isEqualTo(DEFAULT_SORT);
    }

    @Test
    void 페이지는_1부터_세고_정렬은_항목과_방향으로_받는다() {
        Pageable pageable = new PageQuery(3, 20, "title,asc").toPageable(ALLOWED, DEFAULT_SORT);

        assertThat(pageable.getPageNumber()).isEqualTo(2);
        assertThat(pageable.getPageSize()).isEqualTo(20);
        assertThat(pageable.getSort()).isEqualTo(Sort.by("title").ascending());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 15, 100})
    void 허용하지_않은_크기는_거절한다(int size) {
        assertInvalid(new PageQuery(1, size, null), "size");
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void 첫_페이지보다_앞은_거절한다(int page) {
        assertInvalid(new PageQuery(page, 10, null), "page");
    }

    @ParameterizedTest
    @ValueSource(strings = {"password,asc", "title", "title,up", "title,asc,desc", ",asc", ""})
    void 허용하지_않은_정렬은_거절한다(String sort) {
        assertInvalid(new PageQuery(1, 10, sort), "sort");
    }

    private static void assertInvalid(PageQuery query, String field) {
        BusinessException e = catchThrowableOfType(BusinessException.class,
                () -> query.toPageable(ALLOWED, DEFAULT_SORT));

        assertThat(e.code()).isEqualTo(ErrorCode.VALIDATION_FAILED);
        assertThat(e.fieldErrors()).extracting(ApiError.FieldError::field).containsExactly(field);
    }
}
