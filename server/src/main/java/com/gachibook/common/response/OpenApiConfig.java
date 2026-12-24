package com.gachibook.common.response;

import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import java.util.List;
import java.util.Set;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 실패 응답을 명세 전체에 등록하는 설정 (001 research R4). 명세 공개는 springdoc.api-docs.enabled로 켠다 */
@Configuration(proxyBeanMethods = false)
public class OpenApiConfig {

    private static final String FAILURE = "ApiFailure";

    @Bean
    OpenApiCustomizer apiFailureCustomizer() {
        return openApi -> {
            if (openApi.getComponents() == null) {
                openApi.setComponents(new Components());
            }
            openApi.setInfo(new Info().title("GachiBook API").version("1"));
            // 배포 주소마다 달라지는 값이라 커밋하는 명세에서 제외
            openApi.setServers(null);
            ModelConverters.getInstance(true).readAll(ApiError.class).forEach(openApi.getComponents()::addSchemas);
            openApi.getComponents().getSchemas().forEach((name, schema) -> {
                allowNullReferences(schema);
                if (name.startsWith(ApiResult.class.getSimpleName())) {
                    narrowToSuccess(name, schema);
                }
            });
            openApi.getComponents().addSchemas(FAILURE, failureSchema());
            if (openApi.getPaths() == null) {
                return;
            }
            openApi.getPaths().values().stream()
                    .flatMap(path -> path.readOperations().stream())
                    .forEach(operation -> operation.getResponses().addApiResponse("default", failureResponse()));
        };
    }

    // 다른 스키마를 가리키는 칸($ref)은 types에 적은 "null"이 생성 타입에 나오지 않으므로 "그 스키마 또는 null"로 풀어 씀
    private static void allowNullReferences(Schema<?> schema) {
        if (schema.getProperties() == null) {
            return;
        }
        schema.getProperties().replaceAll((name, property) -> {
            if (property.get$ref() == null || property.getTypes() == null || !property.getTypes().contains("null")) {
                return property;
            }
            Schema<Object> nullable = new Schema<>();
            nullable.setDescription(property.getDescription());
            nullable.setAnyOf(List.of(new Schema<>().$ref(property.get$ref()), ofType("null")));
            return nullable;
        });
    }

    // 실패는 default 응답이 따로 나타내므로 성공 스키마에서는 error가 늘 null. 생성 타입이 success로 갈리게 한다
    private static void narrowToSuccess(String name, Schema<?> schema) {
        schema.addProperty("success", constant(true));
        schema.addProperty("error", ofType("null"));
        if (name.equals(ApiResult.class.getSimpleName() + Void.class.getSimpleName())) {
            schema.addProperty("data", ofType("null"));
        }
    }

    private static Schema<?> constant(boolean value) {
        Schema<Object> schema = ofType("boolean");
        schema.setConst(value);
        return schema;
    }

    private static Schema<Object> ofType(String type) {
        Schema<Object> schema = new Schema<>();
        schema.setTypes(Set.of(type));
        return schema;
    }

    private static Schema<?> failureSchema() {
        Schema<Object> failure = ofType("object");
        failure.addProperty("success", constant(false));
        failure.addProperty("data", ofType("null"));
        failure.addProperty("error", new Schema<>().$ref("#/components/schemas/ApiError"));
        failure.setRequired(List.of("success", "data", "error"));
        return failure;
    }

    private static ApiResponse failureResponse() {
        return new ApiResponse().description("실패")
                .content(new Content().addMediaType("application/json",
                        new MediaType().schema(new Schema<>().$ref("#/components/schemas/" + FAILURE))));
    }
}
