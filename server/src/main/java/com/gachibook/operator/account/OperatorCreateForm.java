package com.gachibook.operator.account;

import com.gachibook.common.login.LoginEmail;
import com.gachibook.common.security.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.Set;

/** 운영자 계정 만들기 요청. 이름과 이메일은 저장할 모양으로 바꾼 뒤 확인한다 (002 A-24) */
public record OperatorCreateForm(
        @NotBlank(message = "이름을 입력해 주십시오.")
        @Size(max = OperatorAccount.NAME_MAX_LENGTH, message = "이름은 {max}자까지 쓸 수 있습니다.") String name,
        @NotBlank(message = "이메일을 입력해 주십시오.")
        @Email(message = "이메일 형식에 맞게 입력해 주십시오.")
        @Size(max = LoginEmail.MAX_LENGTH, message = "이메일은 {max}자까지 쓸 수 있습니다.") String email,
        @NotEmpty(message = "역할을 하나 이상 골라 주십시오.") Set<Role> roles) {

    public OperatorCreateForm {
        name = name == null ? null : name.strip();
        email = email == null ? null : LoginEmail.normalize(email);
    }
}
