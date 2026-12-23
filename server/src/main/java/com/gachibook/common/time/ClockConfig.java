package com.gachibook.common.time;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;
import tools.jackson.databind.module.SimpleModule;

@Configuration(proxyBeanMethods = false)
public class ClockConfig {

    public static final ZoneId KST = ZoneId.of("Asia/Seoul");

    @Bean
    Clock clock() {
        return Clock.system(KST);
    }

    // 001 api-common 6장: Instant의 기본 직렬화는 UTC("Z")라 +09:00으로 변경
    @Bean
    JsonMapperBuilderCustomizer kstDateTimeCustomizer() {
        SimpleModule module = new SimpleModule("kst-date-time");
        module.addSerializer(Instant.class, new ValueSerializer<Instant>() {
            @Override
            public void serialize(Instant value, JsonGenerator gen, SerializationContext context) {
                gen.writeString(format(value));
            }
        });
        module.addSerializer(OffsetDateTime.class, new ValueSerializer<OffsetDateTime>() {
            @Override
            public void serialize(OffsetDateTime value, JsonGenerator gen, SerializationContext context) {
                gen.writeString(format(value.toInstant()));
            }
        });
        return builder -> builder.addModule(module);
    }

    private static String format(Instant value) {
        return DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(value.atZone(KST));
    }
}
