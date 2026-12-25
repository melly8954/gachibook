package com.gachibook.host.profile;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** 활동명의 규칙 (005 research R3) */
public final class ActivityName {

    public static final int MAX_LENGTH = 30;

    // 전각 공백과 줄바꿈하지 않는 공백까지
    private static final Pattern SPACES = Pattern.compile("[\\s\\p{Z}]+");

    /** 저장하는 형태로 바꾼 활동명이 1~30자인지 확인 */
    @Target(ElementType.FIELD)
    @Retention(RetentionPolicy.RUNTIME)
    @Constraint(validatedBy = Checker.class)
    public @interface Valid {

        String message() default "활동명은 1~30자로 입력해 주세요.";

        Class<?>[] groups() default {};

        Class<? extends Payload>[] payload() default {};
    }

    public static class Checker implements ConstraintValidator<Valid, String> {

        @Override
        public boolean isValid(String value, ConstraintValidatorContext context) {
            return ActivityName.isValid(value);
        }
    }

    private ActivityName() {
    }

    /** 보이는 이름. 한글 표현을 맞추고, 앞뒤 공백을 빼고, 이어진 공백을 하나로 줄인다 */
    static String normalize(String name) {
        return SPACES.matcher(Normalizer.normalize(name, Normalizer.Form.NFC)).replaceAll(" ").strip();
    }

    /** 중복과 검색에 쓰는 비교용 값. 공백을 모두 빼고 소문자로 바꾼다 */
    public static String keyOf(String name) {
        return normalize(name).replace(" ", "").toLowerCase(Locale.ROOT);
    }

    static boolean isValid(String name) {
        if (name == null) {
            return false;
        }
        String stored = normalize(name);
        return !stored.isEmpty() && stored.codePointCount(0, stored.length()) <= MAX_LENGTH;
    }
}
