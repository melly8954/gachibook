package com.gachibook.member.account;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.regex.Pattern;

/** 휴대폰 번호의 규칙. 표기 차이로 검색에서 놓치지 않게 숫자만 저장한다 (004 research R10) */
public final class PhoneNumber {

    private static final Pattern STORED = Pattern.compile("010[0-9]{8}|01[16-9][0-9]{7,8}");
    private static final Pattern SEPARATORS = Pattern.compile("[-\\s]");

    /** 하이픈과 공백을 뺀 값이 휴대폰 번호인지 확인 */
    @Target(ElementType.FIELD)
    @Retention(RetentionPolicy.RUNTIME)
    @Constraint(validatedBy = Checker.class)
    public @interface Valid {

        String message() default "휴대폰 번호를 확인해 주세요. 예: 010-1234-5678";

        Class<?>[] groups() default {};

        Class<? extends Payload>[] payload() default {};
    }

    public static class Checker implements ConstraintValidator<Valid, String> {

        @Override
        public boolean isValid(String value, ConstraintValidatorContext context) {
            return PhoneNumber.isValid(value);
        }
    }

    private PhoneNumber() {
    }

    /** 숫자만 남긴 저장 형태 */
    public static String normalize(String phone) {
        return SEPARATORS.matcher(phone).replaceAll("");
    }

    static boolean isValid(String phone) {
        return phone != null && STORED.matcher(normalize(phone)).matches();
    }
}
