package com.gachibook.member.account;

import com.gachibook.common.login.PasswordPolicy;
import com.gachibook.common.login.PasswordPolicy.Violation;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.List;

/** 회원이 새로 정하는 비밀번호의 입력 검사. 규칙의 원천은 {@link PasswordPolicy}다 (004 FR-001, C-08) */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = NewPassword.Checker.class)
public @interface NewPassword {

    String message() default "비밀번호는 8자 이상이며 영문, 숫자, 특수문자를 모두 포함해야 해요.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Checker implements ConstraintValidator<NewPassword, String> {

        private static final String TOO_LONG = "비밀번호가 너무 길어요. 영문 기준 72자 이하로 입력해 주세요.";

        @Override
        public boolean isValid(String value, ConstraintValidatorContext context) {
            List<Violation> violations = PasswordPolicy.check(value == null ? "" : value);
            if (violations.contains(Violation.TOO_LONG)) {
                context.disableDefaultConstraintViolation();
                context.buildConstraintViolationWithTemplate(TOO_LONG).addConstraintViolation();
            }
            return violations.isEmpty();
        }
    }
}
