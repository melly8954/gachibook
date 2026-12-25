package com.gachibook.host.profile;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 앞뒤 공백을 뺀 글이 1자에서 {@code max}자까지인지 확인. DB처럼 글자 단위로 센다 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = TextLength.Checker.class)
public @interface TextLength {

    int max();

    String message();

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Checker implements ConstraintValidator<TextLength, String> {

        private int max;

        @Override
        public void initialize(TextLength rule) {
            max = rule.max();
        }

        @Override
        public boolean isValid(String value, ConstraintValidatorContext context) {
            return fits(value, max);
        }

        static boolean fits(String value, int max) {
            if (value == null) {
                return false;
            }
            String stored = value.strip();
            return !stored.isEmpty() && stored.codePointCount(0, stored.length()) <= max;
        }
    }
}
