package com.gachibook.member.account;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 회원 이름의 규칙 (004 research R10) */
public final class MemberName {

    public static final int MAX_LENGTH = 50;

    /** 앞뒤 공백을 뺀 이름이 1~50자인지 확인 */
    @Target(ElementType.FIELD)
    @Retention(RetentionPolicy.RUNTIME)
    @Constraint(validatedBy = Checker.class)
    public @interface Valid {

        String message() default "이름은 1~50자로 입력해 주세요.";

        Class<?>[] groups() default {};

        Class<? extends Payload>[] payload() default {};
    }

    public static class Checker implements ConstraintValidator<Valid, String> {

        @Override
        public boolean isValid(String value, ConstraintValidatorContext context) {
            return MemberName.isValid(value);
        }
    }

    private MemberName() {
    }

    /** 앞뒤 공백을 뺀 저장 형태 */
    public static String normalize(String name) {
        return name.strip();
    }

    static boolean isValid(String name) {
        if (name == null) {
            return false;
        }
        String stored = normalize(name);
        return !stored.isEmpty() && stored.codePointCount(0, stored.length()) <= MAX_LENGTH;
    }
}
