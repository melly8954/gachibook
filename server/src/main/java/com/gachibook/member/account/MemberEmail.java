package com.gachibook.member.account;

import com.gachibook.common.login.LoginEmail;
import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 회원이 입력하는 이메일의 입력 검사 */
@NotBlank(message = "이메일을 입력해 주세요.")
@Email(message = "이메일 형식에 맞게 입력해 주세요.")
@Size(max = LoginEmail.MAX_LENGTH, message = "이메일은 254자 이하로 입력해 주세요.")
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = {})
public @interface MemberEmail {

    String message() default "";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
