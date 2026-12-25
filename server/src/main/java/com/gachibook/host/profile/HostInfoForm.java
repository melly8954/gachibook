package com.gachibook.host.profile;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import jakarta.validation.constraints.NotNull;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 입점 신청 요청 (005 FR-001, host-api 1장) */
@HostInfoForm.BusinessInfo
public record HostInfoForm(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "개인인지 사업자인지 골라 주세요.") HostKind kind,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @ActivityName.Valid String activityName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        @TextLength(max = HostInfo.INTRO_MAX_LENGTH, message = "소개는 1~1,000자로 입력해 주세요.") String intro,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "하이픈과 공백이 있어도 된다")
        @HostPhone.Valid String phone,
        @Schema(description = "상호. 사업자이면 필요하고 개인이면 무시한다", types = {"string", "null"}) String businessName,
        @Schema(description = "사업자등록번호. 하이픈이 있어도 된다. 사업자이면 필요하고 개인이면 무시한다",
                types = {"string", "null"}) String businessNumber) implements BusinessFields {

    /** 사업자이면 상호와 사업자등록번호가 있는지 확인 */
    @Target(ElementType.TYPE)
    @Retention(RetentionPolicy.RUNTIME)
    @Constraint(validatedBy = BusinessInfoChecker.class)
    @interface BusinessInfo {

        String message() default "";

        Class<?>[] groups() default {};

        Class<? extends Payload>[] payload() default {};
    }

    public static class BusinessInfoChecker implements ConstraintValidator<BusinessInfo, BusinessFields> {

        @Override
        public boolean isValid(BusinessFields form, ConstraintValidatorContext context) {
            if (form.kind() != HostKind.BUSINESS) {
                return true;
            }
            context.disableDefaultConstraintViolation();
            boolean name = TextLength.Checker.fits(form.businessName(), HostInfo.BUSINESS_NAME_MAX_LENGTH);
            boolean number = BusinessNumber.isValid(form.businessNumber());
            if (!name) {
                report(context, "businessName", "상호는 1~100자로 입력해 주세요.");
            }
            if (!number) {
                report(context, "businessNumber", "사업자등록번호 10자리를 확인해 주세요.");
            }
            return name && number;
        }

        private static void report(ConstraintValidatorContext context, String field, String message) {
            context.buildConstraintViolationWithTemplate(message).addPropertyNode(field).addConstraintViolation();
        }
    }

    public HostInfo toInfo() {
        return new HostInfo(kind, activityName, intro, phone, businessName, businessNumber);
    }

    // 개인정보가 로그에 남지 않게 함 (012 FR-005)
    @Override
    public String toString() {
        return "HostInfoForm[가림]";
    }
}
