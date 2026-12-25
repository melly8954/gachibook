package com.gachibook.host.profile;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.regex.Pattern;

/** 호스트 연락처의 규칙. 휴대폰, 지역 번호, 070을 받고 숫자만 저장한다 (005 research R10) */
public final class HostPhone {

    private static final Pattern STORED = Pattern.compile("0[0-9]{8,10}");
    private static final Pattern SEPARATORS = Pattern.compile("[-\\s]");

    /** 하이픈과 공백을 뺀 값이 0으로 시작하는 9~11자리인지 확인 */
    @Target(ElementType.FIELD)
    @Retention(RetentionPolicy.RUNTIME)
    @Constraint(validatedBy = Checker.class)
    public @interface Valid {

        String message() default "연락처를 확인해 주세요. 예: 02-123-4567";

        Class<?>[] groups() default {};

        Class<? extends Payload>[] payload() default {};
    }

    public static class Checker implements ConstraintValidator<Valid, String> {

        @Override
        public boolean isValid(String value, ConstraintValidatorContext context) {
            return HostPhone.isValid(value);
        }
    }

    private HostPhone() {
    }

    /** 숫자만 남긴 저장 형태 */
    static String normalize(String phone) {
        return SEPARATORS.matcher(phone).replaceAll("");
    }

    static boolean isValid(String phone) {
        return phone != null && STORED.matcher(normalize(phone)).matches();
    }
}
