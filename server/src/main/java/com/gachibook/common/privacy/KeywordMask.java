package com.gachibook.common.privacy;

import java.util.regex.Pattern;

/** 기록에 적을 검색어 가리기. 탈퇴한 뒤에도 회원의 정보가 남지 않게 한다 (012 FR-002, research R8) */
public final class KeywordMask {

    private static final String HIDDEN = "***";
    private static final String HIDDEN_PHONE = "****";
    private static final Pattern SEPARATORS = Pattern.compile("[-\\s]");
    private static final Pattern LONG_NUMBER = Pattern.compile("[0-9]{10,}");
    private static final Pattern PART_OF_NUMBER = Pattern.compile("[0-9]{4,9}");
    private static final int PART_TAIL = 2;

    private KeywordMask() {
    }

    /** 이메일이나 그 일부. {@code @}가 없으면 전체를 아이디로 본다 */
    public static String email(String keyword) {
        String stripped = keyword.strip();
        if (stripped.startsWith("@")) {
            return HIDDEN + stripped;
        }
        return stripped.contains("@") ? EmailMask.mask(stripped) : withoutAt(EmailMask.mask(stripped + "@"));
    }

    private static String withoutAt(String masked) {
        return masked.substring(0, masked.length() - 1);
    }

    /** 연락처나 그 일부. 짧은 번호에 끝 4자리를 남기면 검색어가 드러나 2자리만 남긴다 */
    public static String phone(String keyword) {
        String digits = SEPARATORS.matcher(keyword).replaceAll("");
        if (LONG_NUMBER.matcher(digits).matches()) {
            return PhoneMask.mask(digits);
        }
        return PART_OF_NUMBER.matcher(digits).matches()
                ? HIDDEN_PHONE + digits.substring(digits.length() - PART_TAIL) : HIDDEN_PHONE;
    }

    /** 이름이나 활동명. 한 글자면 모두 가린다 */
    public static String name(String keyword) {
        String stripped = keyword.strip();
        int first = stripped.offsetByCodePoints(0, 1);
        return first == stripped.length() ? HIDDEN : stripped.substring(0, first) + HIDDEN;
    }
}
