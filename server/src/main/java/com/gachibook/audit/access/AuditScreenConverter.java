package com.gachibook.audit.access;

import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

/** 목록 조건의 화면 ID 변환. 기본 변환은 상수의 이름({@code A_05})만 받는다 */
@Component
class AuditScreenConverter implements Converter<String, AuditScreen> {

    @Override
    public AuditScreen convert(String source) {
        return source.isBlank() ? null : AuditScreen.of(source.strip());
    }
}
