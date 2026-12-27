package com.gachibook.common.search;

import com.gachibook.common.response.ApiError;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.StringExpression;
import java.text.Normalizer;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 검색어에서 나눈 단어들. 단어가 모두 들어 있는 것을 찾는다 (007 research R3)
 *
 * <p>NFC로 바꾼 값이므로 비교할 글도 NFC여야 한다.
 *
 * @param words 비어 있으면 조건이 없는 것이다
 */
public record SearchKeyword(List<String> words) {

    private static final int MAX_LENGTH = 100;
    private static final Pattern SPACES = Pattern.compile("(?U)\\s+");

    /**
     * 요청의 검색어 읽기
     *
     * @param keyword 없으면 null
     * @param errors 너무 길면 여기에 더한다. 다른 칸의 오류와 함께 알리기 위해서다
     */
    public static SearchKeyword read(String keyword, List<ApiError.FieldError> errors) {
        if (keyword == null) {
            return new SearchKeyword(List.of());
        }
        // PostgreSQL이 받지 못해 500이 되는 값을 미리 거절
        if (keyword.indexOf('\0') >= 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST);
        }
        String text = Normalizer.normalize(keyword, Normalizer.Form.NFC).strip();
        if (text.codePointCount(0, text.length()) > MAX_LENGTH) {
            errors.add(new ApiError.FieldError("keyword", "검색어는 100자까지 입력할 수 있어요."));
        }
        return new SearchKeyword(SPACES.splitAsStream(text).filter(word -> !word.isEmpty()).distinct().toList());
    }

    /** 자모가 나뉜 한글로 저장됐을 수 있는 글을 비교할 수 있게 바꾼 식 */
    public static StringExpression normalized(StringExpression text) {
        return Expressions.stringTemplate("function('normalize', {0})", text);
    }
}
