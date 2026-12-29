package com.gachibook.program.search;

import com.gachibook.common.response.ApiError;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.common.search.SearchKeyword;
import com.gachibook.program.ProgramLevel;
import com.gachibook.program.ProgramType;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** 값을 확인한 목록의 조건. 비어 있는 목록과 null은 조건이 없는 것이다 (007 research R3, R9) */
record ProgramSearchCondition(List<String> words, List<Long> categoryIds, Long hostId, SchedulePeriod period,
        List<String> sidos, List<String> regionCodes, List<ProgramLevel> levels, List<Long> priceRangeIds,
        List<ProgramType> types, boolean bookableOnly, ProgramSort sort, int size, ProgramCursor cursor) {

    static final int DEFAULT_SIZE = 10;
    /** 웹은 넓은 화면이 4열이라 12개씩 부른다 (001 FR-007) */
    private static final List<Integer> SIZES = List.of(DEFAULT_SIZE, 12);
    private static final int LAST_YEAR = 9999;
    private static final int SIDO_CODE_LENGTH = 2;

    static ProgramSearchCondition from(ProgramSearchRequest request) {
        requireReadable(request);
        ProgramSort sort = request.sort() == null ? ProgramSort.SCHEDULE
                : ProgramSort.find(request.sort()).orElse(null);
        List<ApiError.FieldError> errors = new ArrayList<>();
        SearchKeyword keyword = SearchKeyword.read(request.keyword(), errors);
        if (request.dateFrom() != null && request.dateTo() != null && request.dateFrom().isAfter(request.dateTo())) {
            errors.add(new ApiError.FieldError("dateTo", "끝 날짜는 시작 날짜와 같거나 뒤여야 해요."));
        }
        if (sort == null) {
            errors.add(new ApiError.FieldError("sort", "이 목록에서 쓸 수 없는 정렬이에요."));
        }
        int size = request.size() == null ? DEFAULT_SIZE : request.size();
        if (!SIZES.contains(size)) {
            errors.add(new ApiError.FieldError("size", "이 목록에서 쓸 수 없는 개수예요."));
        }
        if (!errors.isEmpty()) {
            throw BusinessException.invalidFields(errors);
        }
        return new ProgramSearchCondition(
                keyword.words(),
                orEmpty(request.categoryId()), request.hostId(),
                SchedulePeriod.ofDates(request.dateFrom(), request.dateTo()),
                wholeSidos(orEmpty(request.sido()), orEmpty(request.regionCode())), orEmpty(request.regionCode()),
                orEmpty(request.level()), orEmpty(request.priceRangeId()), orEmpty(request.type()),
                Boolean.TRUE.equals(request.bookableOnly()), sort, size,
                request.cursor() == null ? null : ProgramCursor.decode(request.cursor(), sort));
    }

    /** 예약 가능한 것만 가까운 일정순으로 */
    static ProgramSearchCondition nearestBookable() {
        return new ProgramSearchCondition(List.of(), List.of(), null, SchedulePeriod.ALL, List.of(), List.of(),
                List.of(), List.of(), List.of(), true, ProgramSort.SCHEDULE, DEFAULT_SIZE, null);
    }

    // 시·군·구를 고른 시·도는 고른 곳만 찾음 (007 program-search-api 1장)
    private static List<String> wholeSidos(List<String> sidos, List<String> regionCodes) {
        return sidos.stream().filter(sido -> regionCodes.stream().noneMatch(
                code -> code.length() > SIDO_CODE_LENGTH && code.startsWith(sido))).toList();
    }

    // PostgreSQL이 받지 못해 500이 되는 값을 미리 거절. 문자열의 NUL과 범위를 넘는 날짜다
    private static void requireReadable(ProgramSearchRequest request) {
        boolean hasNul = Stream.concat(orEmpty(request.sido()).stream(), orEmpty(request.regionCode()).stream())
                .anyMatch(text -> text != null && text.indexOf('\0') >= 0);
        if (hasNul || !isUsable(request.dateFrom()) || !isUsable(request.dateTo())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST);
        }
    }

    private static boolean isUsable(LocalDate date) {
        return date == null || (date.getYear() >= 1 && date.getYear() <= LAST_YEAR);
    }

    private static <T> List<T> orEmpty(List<T> values) {
        return values == null ? List.of() : values;
    }
}
