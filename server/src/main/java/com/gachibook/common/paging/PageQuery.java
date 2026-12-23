package com.gachibook.common.paging;

import com.gachibook.common.response.ApiError;
import com.gachibook.common.response.BusinessException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/** 관리 목록의 요청 값. 모두 생략할 수 있다 (001 api-common 3장) */
public record PageQuery(Integer page, Integer size, String sort) {

    // 001 FR-020: 한 번에 볼 개수는 10, 20, 50 중에서 고르고 기본은 10
    private static final Set<Integer> ALLOWED_SIZES = Set.of(10, 20, 50);
    private static final int DEFAULT_SIZE = 10;

    /**
     * Spring Data의 페이지 요청으로 변환
     *
     * @param allowedSorts 그 목록에서 정렬할 수 있는 항목
     * @param defaultSort 정렬을 생략했을 때의 순서
     */
    public Pageable toPageable(Set<String> allowedSorts, Sort defaultSort) {
        List<ApiError.FieldError> errors = new ArrayList<>();
        if (page != null && page < 1) {
            errors.add(new ApiError.FieldError("page", "페이지는 1부터 시작해요."));
        }
        if (size != null && !ALLOWED_SIZES.contains(size)) {
            errors.add(new ApiError.FieldError("size", "한 번에 10, 20, 50개씩 볼 수 있어요."));
        }
        Sort resolvedSort = sort == null ? defaultSort : parseSort(allowedSorts);
        if (resolvedSort == null) {
            errors.add(new ApiError.FieldError("sort", "이 목록에서 쓸 수 없는 정렬이에요."));
        }
        if (!errors.isEmpty()) {
            throw BusinessException.invalidFields(errors);
        }
        return PageRequest.of(page == null ? 0 : page - 1, size == null ? DEFAULT_SIZE : size, resolvedSort);
    }

    private Sort parseSort(Set<String> allowedSorts) {
        String[] parts = sort.split(",", -1);
        if (parts.length != 2 || !allowedSorts.contains(parts[0])) {
            return null;
        }
        return switch (parts[1]) {
            case "asc" -> Sort.by(parts[0]).ascending();
            case "desc" -> Sort.by(parts[0]).descending();
            default -> null;
        };
    }
}
