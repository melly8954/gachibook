package com.gachibook.common.storage;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.FileSystemResource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** 로컬 디스크 사진을 /files/**로 내보내는 설정. 운영에서는 저장소가 직접 내보낸다 (001 research R8) */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty("gachibook.storage.serve-local-files")
@EnableConfigurationProperties(LocalStorageProperties.class)
class LocalFileServingConfig implements WebMvcConfigurer {

    static final String PATH = "/files/";

    private final LocalStorageProperties properties;

    LocalFileServingConfig(LocalStorageProperties properties) {
        this.properties = properties;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler(PATH + "**")
                // 끝에 /가 없으면 폴더가 아니라 파일로 여겨 찾지 못함
                .addResourceLocations(new FileSystemResource(properties.localDir().toAbsolutePath() + "/"));
    }
}
